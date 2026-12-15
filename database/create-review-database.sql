-- Run only as database administrator. Separate database, separate account.
CREATE DATABASE IF NOT EXISTS medchain_review CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- Create 'medchain_review_app'@'localhost' with a unique password in Workbench first.
-- GRANT ALL PRIVILEGES ON medchain_review.* TO 'medchain_review_app'@'localhost';
-- Never grant global permissions. Flyway creates the tables.
