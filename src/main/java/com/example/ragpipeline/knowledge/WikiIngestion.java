package com.example.ragpipeline.knowledge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class WikiIngestion implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(WikiIngestion.class);
    private static final String UPSERT = """
            INSERT INTO wiki_chunks (file_name, chunk_number, content, ingestion_id)
            VALUES (:fileName, :chunkNumber, :content, :ingestionId)
            ON CONFLICT (file_name, chunk_number) DO UPDATE
            SET content = EXCLUDED.content, ingestion_id = EXCLUDED.ingestion_id
            """;

    private final JdbcClient jdbcClient;
    private final Path directory;
    private final TokenTextSplitter splitter = TokenTextSplitter.builder()
            .withChunkSize(300)
            .withChunkOverlap(40)
            .withMinChunkLengthToEmbed(1)
            .build();

    public WikiIngestion(JdbcClient jdbcClient, @Value("${rag.wiki.directory}") Path directory) {
        this.jdbcClient = jdbcClient;
        this.directory = directory;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments arguments) throws Exception {
        if (Files.notExists(directory)) {
            LOG.info("Wiki directory {} is absent; existing wiki index retained", directory);
            return;
        }

        jdbcClient.sql("LOCK TABLE wiki_chunks IN SHARE ROW EXCLUSIVE MODE").update();
        UUID ingestionId = UUID.randomUUID();
        List<Path> files;
        try (var entries = Files.list(directory)) {
            files = entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                    .sorted()
                    .toList();
        }

        int totalChunks = 0;
        for (Path file : files) {
            String markdown = Files.readString(file).strip();
            if (markdown.isEmpty()) {
                continue;
            }

            int chunkNumber = 0;
            for (Document chunk : splitter.apply(List.of(new Document(markdown)))) {
                jdbcClient.sql(UPSERT)
                        .param("fileName", file.getFileName().toString())
                        .param("chunkNumber", ++chunkNumber)
                        .param("content", chunk.getText())
                        .param("ingestionId", ingestionId)
                        .update();
            }
            totalChunks += chunkNumber;
        }
        jdbcClient.sql("DELETE FROM wiki_chunks WHERE ingestion_id <> :ingestionId")
                .param("ingestionId", ingestionId)
                .update();
        LOG.info("Indexed {} wiki chunks from {} Markdown files", totalChunks, files.size());
    }
}
