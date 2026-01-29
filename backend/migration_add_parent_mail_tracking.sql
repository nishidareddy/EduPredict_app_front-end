ALTER TABLE students ADD COLUMN parent_mail_sent_at DATETIME DEFAULT NULL;
ALTER TABLE students ADD COLUMN last_notified_risk VARCHAR(20) DEFAULT NULL;

-- Add settings column to users table (Faculty can toggle auto-notifications)
ALTER TABLE users ADD COLUMN auto_parent_notification BOOLEAN DEFAULT FALSE;
