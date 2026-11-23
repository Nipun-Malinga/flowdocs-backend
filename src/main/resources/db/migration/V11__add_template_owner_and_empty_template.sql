ALTER TABLE document_templates
    ADD COLUMN owner_id BIGINT NULL,
    ADD CONSTRAINT fk_document_templates_owner_id
        FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE;

-- Seed the built-in "Empty Document" system template unless an admin already created one.
INSERT INTO document_templates (title, template, owner_id)
SELECT 'Empty Document', '{"type":"doc","content":[{"type":"paragraph"}]}', NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1
                  FROM document_templates
                  WHERE title = 'Empty Document'
                    AND owner_id IS NULL);
