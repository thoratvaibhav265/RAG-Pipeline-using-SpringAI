CREATE TABLE wiki_chunks (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    file_name text NOT NULL,
    chunk_number integer NOT NULL CHECK (chunk_number > 0),
    content text NOT NULL CHECK (btrim(content) <> ''),
    ingestion_id uuid NOT NULL,
    UNIQUE (file_name, chunk_number)
);
