-- 로컬 개발용, 배포 서버에서 실행 금지
-- seed-community-dev.ps1이 만든 테스트 계정 3개를 그 프로필·검사·후기까지 지움.
-- 아래 이메일 계정만 지우고 데모 계정, analysis_cache, product_garments는 건드리지 않음.
START TRANSACTION;
CREATE TEMPORARY TABLE dev_users AS
    SELECT id FROM users WHERE email IN
        ('community-dev1@example.com', 'community-dev2@example.com', 'community-dev3@example.com');
CREATE TEMPORARY TABLE dev_inspections AS
    SELECT id FROM inspections WHERE user_id IN (SELECT id FROM dev_users);

DELETE FROM wear_reviews WHERE inspection_id IN (SELECT id FROM dev_inspections);
DELETE FROM inspection_items WHERE inspection_id IN (SELECT id FROM dev_inspections);
DELETE FROM inspection_detections WHERE inspection_id IN (SELECT id FROM dev_inspections);
DELETE FROM inspections WHERE id IN (SELECT id FROM dev_inspections);
DELETE FROM profile_triggers WHERE user_id IN (SELECT id FROM dev_users);
DELETE FROM users WHERE id IN (SELECT id FROM dev_users);

SELECT COUNT(*) AS deleted_accounts FROM dev_users;
DROP TEMPORARY TABLE dev_inspections;
DROP TEMPORARY TABLE dev_users;
COMMIT;
