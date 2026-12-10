--liquibase formatted sql
--changeset idea-support:create-ai-settings-v1
-- 수업 서버 환경변수를 바꿀 수 없어서, 관리자 API로 받은 Gemini 키를 암호문으로 보관한다.
-- value_cipher 는 서버의 AES_KEY(수업 서버가 넣는 비밀값)에서 만든 키로 AES-GCM 암호화한 값이며, 평문 키는 저장하지 않는다.
CREATE TABLE ai_settings (name VARCHAR(50) PRIMARY KEY, value_cipher TEXT NOT NULL, updated_at TIMESTAMP(6) NOT NULL);
