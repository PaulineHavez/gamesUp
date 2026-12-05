-- Rename the "command" domain to "purchase": tables, column, constraints and indexes

-- Drop the foreign keys and the check constraint before renaming what they reference
ALTER TABLE command_lines DROP FOREIGN KEY fk_command_lines_command;
ALTER TABLE command_lines DROP FOREIGN KEY fk_command_lines_edition;
ALTER TABLE command_lines DROP CHECK ck_command_lines_quantity;
ALTER TABLE commands DROP FOREIGN KEY fk_commands_user;

RENAME TABLE commands TO purchases, command_lines TO purchase_lines;

ALTER TABLE purchase_lines RENAME COLUMN command_id TO purchase_id;

-- MySQL kept the indexes created for the foreign keys: rename them too
ALTER TABLE purchases RENAME INDEX fk_commands_user TO fk_purchases_user;
ALTER TABLE purchase_lines RENAME INDEX fk_command_lines_command TO fk_purchase_lines_purchase;
ALTER TABLE purchase_lines RENAME INDEX fk_command_lines_edition TO fk_purchase_lines_edition;

ALTER TABLE purchases
    ADD CONSTRAINT fk_purchases_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE purchase_lines
    ADD CONSTRAINT fk_purchase_lines_purchase FOREIGN KEY (purchase_id) REFERENCES purchases (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_purchase_lines_edition FOREIGN KEY (edition_id) REFERENCES editions (id),
    ADD CONSTRAINT ck_purchase_lines_quantity CHECK (quantity >= 0);
