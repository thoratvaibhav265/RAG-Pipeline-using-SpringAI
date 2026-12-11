CREATE TABLE announcements (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug text NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    title text NOT NULL CHECK (btrim(title) <> ''),
    body text NOT NULL CHECK (btrim(body) <> ''),
    published_at timestamptz NOT NULL,
    expires_at timestamptz,
    CHECK (expires_at IS NULL OR expires_at > published_at)
);

CREATE INDEX announcements_published_at_idx ON announcements (published_at DESC);

CREATE TABLE release_notes (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product text NOT NULL CHECK (btrim(product) <> ''),
    version text NOT NULL CHECK (btrim(version) <> ''),
    title text NOT NULL CHECK (btrim(title) <> ''),
    body text NOT NULL CHECK (btrim(body) <> ''),
    released_on date NOT NULL,
    UNIQUE (product, version)
);

CREATE INDEX release_notes_released_on_idx ON release_notes (released_on DESC);

CREATE TABLE faqs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug text NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    category text NOT NULL CHECK (btrim(category) <> ''),
    question text NOT NULL CHECK (btrim(question) <> ''),
    answer text NOT NULL CHECK (btrim(answer) <> ''),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX faqs_category_idx ON faqs (category);
