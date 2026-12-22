-- Remove the retired community feature data after all application references are removed.
-- This script intentionally leaves the historical V1 and V6 migrations unchanged.

-- Preserve emergency contacts while removing the retired COMMUNITY category.
UPDATE emergency_contact
SET contact_type = 'OTHER'
WHERE contact_type = 'COMMUNITY';

-- event_registration is the logical child of community_event.
DROP TABLE IF EXISTS event_registration;
DROP TABLE IF EXISTS community_event;
DROP TABLE IF EXISTS mutual_aid_task;
DROP TABLE IF EXISTS notice;
