CREATE MATERIALIZED VIEW database_knowledge AS
SELECT 'announcements' AS source_table,
       id,
       title,
       concat(body, E'\n', 'Announcement publication (UTC): ', published_at AT TIME ZONE 'UTC',
              CASE WHEN expires_at IS NOT NULL
                   THEN concat('; Announcement expiry (UTC): ', expires_at AT TIME ZONE 'UTC')
                   ELSE '' END) AS content,
       setweight(to_tsvector('english', title), 'A') ||
       setweight(to_tsvector('english', body), 'B') AS search_document
FROM announcements
UNION ALL
SELECT 'release_notes',
       id,
       title,
       concat('Product: ', product, '; Version: ', version,
              '; Released: ', released_on, E'\n', body),
       setweight(to_tsvector('english', concat_ws(' ', product, version, title)), 'A') ||
       setweight(to_tsvector('english', body), 'B')
FROM release_notes
UNION ALL
SELECT 'faqs',
       id,
       question,
       concat('Category: ', category, E'\n', answer),
       setweight(to_tsvector('english', concat_ws(' ', category, question)), 'A') ||
       setweight(to_tsvector('english', answer), 'B')
FROM faqs;

CREATE UNIQUE INDEX database_knowledge_source_idx ON database_knowledge (source_table, id);
