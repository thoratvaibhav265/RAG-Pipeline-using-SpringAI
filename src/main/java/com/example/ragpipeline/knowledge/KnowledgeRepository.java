package com.example.ragpipeline.knowledge;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class KnowledgeRepository {

    private static final String SEARCH = """
            WITH documents AS (
                SELECT 'announcements' AS source_table, id, title,
                       concat(body, E'\n', 'Announcement publication (UTC): ', published_at AT TIME ZONE 'UTC',
                              CASE WHEN expires_at IS NOT NULL
                                   THEN concat('; Announcement expiry (UTC): ', expires_at AT TIME ZONE 'UTC')
                                   ELSE '' END) AS content,
                       setweight(to_tsvector('english', title), 'A') ||
                       setweight(to_tsvector('english', body), 'B') AS search_document
                FROM announcements
                UNION ALL
                SELECT 'release_notes', id, title,
                       concat('Product: ', product, '; Version: ', version,
                              '; Released: ', released_on, E'\n', body),
                       setweight(to_tsvector('english', concat_ws(' ', product, version, title)), 'A') ||
                       setweight(to_tsvector('english', body), 'B')
                FROM release_notes
                UNION ALL
                SELECT 'faqs', id, question,
                       concat('Category: ', category, E'\n', answer),
                       setweight(to_tsvector('english', concat_ws(' ', category, question)), 'A') ||
                       setweight(to_tsvector('english', answer), 'B')
                FROM faqs
            ), search_terms AS (
                SELECT plainto_tsquery('english', term) AS query
                FROM unnest(tsvector_to_array(to_tsvector('english', :question))) AS terms(term)
            )
            SELECT d.source_table, d.id, d.title, d.content
            FROM documents d
            JOIN search_terms t ON d.search_document @@ t.query
            GROUP BY d.source_table, d.id, d.title, d.content, d.search_document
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
                        new Source(row.getString("source_table"), row.getLong("id"), row.getString("title")),
                        row.getString("content")))
                .list();
    }

    public record Source(String table, long id, String title) {
    }

    public record Passage(Source source, String content) {
        public String promptText() {
            return "[%s:%d] %s%n%s".formatted(source.table(), source.id(), source.title(), content);
        }
    }
}
