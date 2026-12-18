-- 시연이나 리허설 뒤에 데모 계정을 seed-demo.ps1을 실행한 직후 상태로 되돌림.
-- @email을 설정한 뒤 실행함 (backend/README.md 참고). analysis_cache는 건드리지 않음.
-- @share: 남기는 후기 2건의 공유. 1(설정하지 않으면 1)이면 켜고 0이면 끔. 배포 서버에서는 0으로 실행함.
-- wear_reviews.shared 컬럼이 필요하므로 새 서버를 한 번 켠 뒤에 실행함.
START TRANSACTION;
SET @user_id = (SELECT id FROM users WHERE email = @email);

-- 남기는 것: seed-demo.ps1이 처음 넣은 검사 (2803591, 2752452 각각 후기가 있는 가장 오래된 검사)
CREATE TEMPORARY TABLE seeded AS
    SELECT MIN(i.id) AS id FROM inspections i
    JOIN wear_reviews w ON w.inspection_id = i.id
    WHERE i.user_id = @user_id
        AND (i.product_url LIKE '%/products/2803591' OR i.product_url LIKE '%/products/2752452')
    GROUP BY SUBSTRING_INDEX(i.product_url, '/', -1);
-- 나머지 검사는 후기, 구매 표시와 함께 모두 지움
CREATE TEMPORARY TABLE scene AS
    SELECT id FROM inspections WHERE user_id = @user_id AND id NOT IN (SELECT id FROM seeded);
DELETE FROM wear_reviews WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspection_items WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspection_detections WHERE inspection_id IN (SELECT id FROM scene);
DELETE FROM inspections WHERE id IN (SELECT id FROM scene);
DROP TEMPORARY TABLE scene;
-- 별점은 seed-demo.ps1과 같게 맞추고, 공유는 @share대로 켜거나 끔
UPDATE wear_reviews SET rating = 3, shared = (COALESCE(@share, 1) = 1)
    WHERE inspection_id IN (SELECT id FROM seeded);
-- 후기를 남긴 검사는 구매 완료
UPDATE inspections SET purchased = true WHERE id IN (SELECT id FROM seeded);
DROP TEMPORARY TABLE seeded;

-- 프로필을 seed 직후 상태로 되돌림. 항목은 A안만 남기고(뺀 것은 다시 넣음), weight는 미리 넣은 후기 2개만큼
DELETE FROM profile_triggers WHERE user_id = @user_id;
INSERT INTO profile_triggers (user_id, trigger_code, weight)
    SELECT id, 'WOOL', 2.0 FROM users WHERE id = @user_id;
INSERT INTO profile_triggers (user_id, trigger_code, weight)
    SELECT id, 'NECK_TIGHT', 1.0 FROM users WHERE id = @user_id;
INSERT INTO profile_triggers (user_id, trigger_code, weight)
    SELECT id, 'PRICKLY_TEXTURE', 2.0 FROM users WHERE id = @user_id;
UPDATE users SET daily_impact = 4, custom_note = NULL WHERE id = @user_id;
COMMIT;
