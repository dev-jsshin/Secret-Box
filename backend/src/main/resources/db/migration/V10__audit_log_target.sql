-- V1에서 이미 audit_logs를 만들어 V9의 CREATE TABLE IF NOT EXISTS가 건너뛰어진다.
-- 그래서 새로 만든 DB에는 아래 두 컬럼이 없어 스키마 검증에서 부팅이 실패했다.
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS target_type VARCHAR(32);
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS target_id VARCHAR(64);
