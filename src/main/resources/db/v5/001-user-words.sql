--liquibase formatted sql
--changeset idea-support:create-user-words-v1
-- 기획 Should "내 단어 직접 입력": 사용자가 넣은 단어는 그 사용자만 고정·생성에 쓸 수 있다.
-- 단어 자체는 words 에 한 번만 저장하고(같은 글자는 재사용), 누가 쓸 수 있는지는 여기에 둔다.
CREATE TABLE user_words (id VARCHAR(36) PRIMARY KEY, user_idx BIGINT NOT NULL, word_id VARCHAR(36) NOT NULL, created_at TIMESTAMP(6) NOT NULL, CONSTRAINT uq_user_word UNIQUE(user_idx,word_id), CONSTRAINT fk_uw_user FOREIGN KEY(user_idx) REFERENCES users(idx), CONSTRAINT fk_uw_word FOREIGN KEY(word_id) REFERENCES words(id));
