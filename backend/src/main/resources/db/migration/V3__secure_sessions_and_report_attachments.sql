ALTER TABLE users
    ADD COLUMN session_version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE report_attachments
    ADD COLUMN storage_scope VARCHAR(30) NOT NULL DEFAULT 'PUBLIC_LEGACY';

ALTER TABLE report_attachments
    ADD CONSTRAINT ck_report_attachment_storage_scope
        CHECK (storage_scope IN ('PUBLIC_LEGACY', 'PRIVATE'));

CREATE INDEX idx_report_attachments_storage_key
    ON report_attachments (storage_key);
