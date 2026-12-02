-- Test user (clear password for the moment, it will be hashed when Spring Security will be used)
INSERT IGNORE INTO users (id, last_name, first_name, email, password, role, phone, created_at, updated_at)
VALUES (UUID(), 'Dupont', 'Jean', 'jean.dupont@gamesup.com', 'password123', 'CLIENT', '0600000000', NOW(), NOW());
