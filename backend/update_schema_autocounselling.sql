-- Add Auto-Counselling Setting to Users Table
ALTER TABLE users ADD COLUMN auto_counselling BOOLEAN DEFAULT FALSE;
