ALTER TABLE messages MODIFY COLUMN type ENUM('text','image','video','file','sticker','audio','system') NOT NULL DEFAULT 'text';
