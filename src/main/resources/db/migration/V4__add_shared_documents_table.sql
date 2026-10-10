CREATE TABLE shared_documents
(
    id          BIGINT AUTO_INCREMENT PRIMARY KEY NOT NULL,
    document_id BIGINT                            NOT NULL,
    user_id     BIGINT                            NOT NULL,
    permission  ENUM ('READ_ONLY', 'READ_WRITE', 'ADMIN') DEFAULT 'READ_ONLY',
    CONSTRAINT fk_shared_document_id
        FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE CASCADE,
    CONSTRAINT fk_shared_user_id
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_shared_document_user
        UNIQUE (document_id, user_id)
);
