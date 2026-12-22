-- V16 cannot reconstruct who sent these invitations. Retain their history
-- without blocking a fresh, explicitly directed request from either person.
UPDATE family_bind
SET status = 'EXPIRED'
WHERE status = 'PENDING'
  AND (initiator_role IS NULL OR TRIM(initiator_role) = '');

CREATE INDEX idx_bind_pair_status ON family_bind (family_id, elder_id, status);
CREATE INDEX idx_bind_elder_status ON family_bind (elder_id, status);
CREATE INDEX idx_checkin_day ON daily_safe_log (user_id, log_date);
CREATE INDEX idx_help_status ON help_log (user_id, status);
CREATE INDEX idx_health_metric_date ON health_record (user_id, type, record_date, id);
