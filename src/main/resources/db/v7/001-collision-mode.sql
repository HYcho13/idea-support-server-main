--liquibase formatted sql
--changeset idea-support:add-collision-mode-v1
ALTER TABLE ideas ADD COLUMN mode VARCHAR(16) NOT NULL DEFAULT 'normal';
ALTER TABLE ideas ADD COLUMN category_ids VARCHAR(200) NOT NULL DEFAULT '';
ALTER TABLE ideas ADD COLUMN category_label VARCHAR(200) NOT NULL DEFAULT '';
