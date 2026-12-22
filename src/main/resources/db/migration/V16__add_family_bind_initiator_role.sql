-- Keep the origin of each new binding application so only its recipient can handle it.
-- Existing historical PENDING rows have no recoverable direction and intentionally remain NULL.
ALTER TABLE family_bind ADD COLUMN initiator_role VARCHAR(32) NULL;
