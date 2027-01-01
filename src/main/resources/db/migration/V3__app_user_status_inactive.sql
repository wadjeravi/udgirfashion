-- V1 allowed the status 'InACTIVE' (typo). The application uses 'INACTIVE'.
UPDATE app_user SET status = 'INACTIVE' WHERE status = 'InACTIVE';
ALTER TABLE app_user DROP CONSTRAINT IF EXISTS app_user_status_check;
ALTER TABLE app_user ADD CONSTRAINT app_user_status_check CHECK (status IN ('ACTIVE','INACTIVE'));
