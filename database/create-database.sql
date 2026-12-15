-- Execute as a MySQL administrator. Flyway creates all application tables.
CREATE DATABASE IF NOT EXISTS medchain CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- Create a dedicated local user using MySQL Workbench's Users and Privileges UI.
-- Then grant the account privileges on medchain.* (including schema migrations).
-- Example, after creating medchain_app@localhost:
-- GRANT ALL PRIVILEGES ON medchain.* TO 'medchain_app'@'localhost';
