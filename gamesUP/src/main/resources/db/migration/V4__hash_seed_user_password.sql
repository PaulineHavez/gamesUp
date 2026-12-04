-- Passwords are now hashed with BCrypt: the login compares the hash, so a clear password
-- can no longer log in. Hash of the test user's password "password123".
UPDATE users
SET password = '$2a$10$9kTyhTshMJzkhawojHGK0.sSrZO.r1DeKTqrAKqnHTgk6SQ4GnUUe'
WHERE email = 'jean.dupont@gamesup.com'
  AND password = 'password123';
