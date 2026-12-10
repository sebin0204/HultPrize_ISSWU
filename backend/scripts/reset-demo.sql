-- 시연이나 리허설 뒤에 데모 계정을 seed-demo.ps1을 실행한 직후 상태로 되돌림.
-- @email을 설정한 뒤 실행함 (backend/README.md 참고). analysis_cache는 건드리지 않음.
START TRANSACTION;
SET @user_id = (SELECT id FROM users WHERE email = @email);

CREATE TEMPORARY TABLE scene AS
    SELECT id FROM inspections WHERE user_id = @user_id AND product_url LIKE '%/products/2245061';
DELETE FROM wear_reviews WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspection_items WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspection_detections WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspections WHERE id IN (SELECT id FROM scene);
DROP TEMPORARY TABLE scene;

-- 시연 중에 수락한 제안 항목을 빼고, 올라간 weight를 미리 넣은 후기 2개만큼으로 되돌림
DELETE FROM profile_triggers
    WHERE user_id = @user_id AND trigger_code NOT IN ('WOOL', 'PRICKLY_TEXTURE', 'NECK_TIGHT');
UPDATE profile_triggers
    SET weight = IF(trigger_code = 'NECK_TIGHT', 1.0, 2.0)
    WHERE user_id = @user_id;
COMMIT;
