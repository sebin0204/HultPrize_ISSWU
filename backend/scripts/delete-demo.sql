-- 데모 계정을 통째로 지움 (계정, 프로필, 검사, 후기, 구매 표시). seed-demo.ps1로 다시 만들 때 씀.
-- @email을 설정한 뒤 실행함 (backend/README.md 참고). 이메일이 맞는 계정이 없으면 아무것도 지우지 않음.
-- analysis_cache는 건드리지 않음.
START TRANSACTION;
SET @user_id = (SELECT id FROM users WHERE email = @email);

DELETE FROM wear_reviews WHERE inspection_id IN (SELECT id FROM inspections WHERE user_id = @user_id);
DELETE FROM inspection_items WHERE inspection_id IN (SELECT id FROM inspections WHERE user_id = @user_id);
DELETE FROM inspection_detections WHERE inspection_id IN (SELECT id FROM inspections WHERE user_id = @user_id);
DELETE FROM inspections WHERE user_id = @user_id;
DELETE FROM profile_triggers WHERE user_id = @user_id;
DELETE FROM users WHERE id = @user_id;
COMMIT;
