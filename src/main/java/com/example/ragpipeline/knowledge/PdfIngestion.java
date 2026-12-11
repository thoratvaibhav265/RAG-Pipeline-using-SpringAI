package com.example.ragpipeline.knowledge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PdfIngestion implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(PdfIngestion.class);
    private static final String UPSERT = """
            INSERT INTO pdf_chunks (file_name, page_number, chunk_number, content, ingestion_id)
            VALUES (:fileName, :pageNumber, :chunkNumber, :content, :ingestionId)
            ON CONFLICT (file_name, page_number, chunk_number) DO UPDATE
            SET content = EXCLUDED.content, ingestion_id = EXCLUDED.ingestion_id
            """;

    private final JdbcClient jdbcClient;
    private final Path directory;
    private final TokenTextSplitter splitter = TokenTextSplitter.builder()
            .withChunkSize(300)
            .withChunkOverlap(40)
            .withMinChunkLengthToEmbed(1)
            .build();

    public PdfIngestion(JdbcClient jdbcClient, @Value("${rag.pdf.directory}") Path directory) {
        this.jdbcClient = jdbcClient;
        this.directory = directory;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments arguments) throws Exception {
        if (Files.notExists(directory)) {
            LOG.info("PDF directory {} is absent; existing PDF index retained", directory);
            return;
        }

        // Serialize refreshes while allowing chat queries to see the previous committed index.
        jdbcClient.sql("LOCK TABLE pdf_chunks IN SHARE ROW EXCLUSIVE MODE").update();
        UUID ingestionId = UUID.randomUUID();
        List<Path> pdfs;
        try (var entries = Files.list(directory)) {
            pdfs = entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                    .sorted()
                    .toList();
        }

        int totalChunks = 0;
        for (Path pdf : pdfs) {
            totalChunks += ingest(pdf, ingestionId);
        }
        jdbcClient.sql("DELETE FROM pdf_chunks WHERE ingestion_id <> :ingestionId")
                .param("ingestionId", ingestionId)
                .update();
        LOG.info("Indexed {} PDF chunks from {} files", totalChunks, pdfs.size());
    }

    private int ingest(Path pdf, UUID ingestionId) {
        List<Document> pages = new PagePdfDocumentReader(new FileSystemResource(pdf)).read();
        int written = 0;
        for (Document page : pages) {
            String text = page.getText().lines()
                    .map(line -> line.strip().replaceAll("\\h+", " "))
                    .collect(Collectors.joining("\n")).strip();
            if (text.isEmpty()) {
                continue;
            }
            int pageNumber = ((Number) page.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER))
                    .intValue();
            int chunkNumber = 0;
            for (Document chunk : splitter.apply(List.of(new Document(text)))) {
                jdbcClient.sql(UPSERT)
                        .param("fileName", pdf.getFileName().toString())
                        .param("pageNumber", pageNumber)
                        .param("chunkNumber", ++chunkNumber)
                        .param("content", chunk.getText())
                        .param("ingestionId", ingestionId)
                        .update();
            }
            written += chunkNumber;
        }
        if (written == 0) {
            LOG.warn("No extractable text in PDF {}", pdf.getFileName());
        }
        return written;
    }
}
