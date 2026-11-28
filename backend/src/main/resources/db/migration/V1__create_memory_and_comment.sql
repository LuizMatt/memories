CREATE TABLE memory (
    id          UUID          PRIMARY KEY,
    title       VARCHAR(120)  NOT NULL,
    description VARCHAR(5000) NOT NULL,
    image_key   VARCHAR(100)  NOT NULL,
    favorite    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_memory_created_at ON memory (created_at DESC);

CREATE TABLE memory_comment (
    id          UUID          PRIMARY KEY,
    memory_id   UUID          NOT NULL REFERENCES memory (id) ON DELETE CASCADE,
    author_name VARCHAR(80)   NOT NULL,
    content     VARCHAR(1000) NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_memory_comment_memory_created
    ON memory_comment (memory_id, created_at);
