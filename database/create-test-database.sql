-- Run only as database administrator. Separate database, separate account.
CREATE DATABASE IF NOT EXISTS medchain_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- Create 'medchain_test_app'@'localhost' with a unique password in Workbench first.
-- GRANT ALL PRIVILEGES ON medchain_test.* TO 'medchain_test_app'@'localhost';
-- Never grant global permissions. Flyway creates the tables.
