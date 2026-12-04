-- Development only (loaded by the dev profile, see application-dev.properties): never in production,
-- because the password is known. Admin account: admin@gamesup.com / admin12345
INSERT IGNORE INTO users (id, last_name, first_name, email, password, role, phone, created_at, updated_at)
VALUES (UUID(), 'Admin', 'GamesUp', 'admin@gamesup.com', '$2a$10$YZI8EpHHiFiWJtlWC6EUBOnN6s/imRak7JYz4L.0Jv7oPXwZemH6i', 'ADMIN', NULL, NOW(), NOW());
