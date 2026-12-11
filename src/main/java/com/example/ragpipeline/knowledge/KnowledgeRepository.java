package com.example.ragpipeline.knowledge;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class KnowledgeRepository {

    private static final String SEARCH = """
            WITH documents AS (
                SELECT source_table, id, title, NULL::integer AS page, content, search_document
                FROM database_knowledge
                UNION ALL
                SELECT 'pdf_chunks', id, file_name, page_number, content,
                       setweight(to_tsvector('english', replace(replace(file_name, '_', ' '), '-', ' ')), 'A') ||
                       setweight(to_tsvector('english', content), 'B')
                FROM pdf_chunks
                UNION ALL
                SELECT 'wiki_chunks', id, file_name, NULL::integer, content,
                       setweight(to_tsvector('english', replace(file_name, '-', ' ')), 'A') ||
                       setweight(to_tsvector('english', content), 'B')
                FROM wiki_chunks
            ), search_terms AS (
                SELECT plainto_tsquery('english', term) AS query
                FROM unnest(tsvector_to_array(to_tsvector('english', :question))) AS terms(term)
            )
            SELECT d.source_table, d.id, d.title, d.page, d.content
            FROM documents d
            JOIN search_terms t ON d.search_document @@ t.query
            GROUP BY d.source_table, d.id, d.title, d.page, d.content, d.search_document
            ORDER BY count(*) DESC,
                     sum(ts_rank(d.search_document, t.query)) DESC,
                     d.source_table, d.id
            LIMIT 5
            """;

    private final JdbcClient jdbcClient;

    public KnowledgeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<Passage> search(String question) {
        return jdbcClient.sql(SEARCH)
                .param("question", question)
                .query((row, index) -> new Passage(
                        new Source(row.getString("source_table"), row.getLong("id"), row.getString("title"),
                                row.getObject("page", Integer.class)),
                        row.getString("content")))
                .list();
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Source(String table, long id, String title, Integer page) {
    }

    public record Passage(Source source, String content) {
        public String promptText() {
            String location = source.page() == null ? source.title() : source.title() + ", page " + source.page();
            return "[%s:%d] %s%n%s".formatted(source.table(), source.id(), location, content);
        }
    }
}
