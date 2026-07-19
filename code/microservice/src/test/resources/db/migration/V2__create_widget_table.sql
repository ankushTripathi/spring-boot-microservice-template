CREATE TABLE widget (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    quantity INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    updated_by VARCHAR(255),
    version BIGINT
);
