-- 예전 느낌 코드(feedbacks)로 저장한 착용 후기를 feeling, discomforts로 옮김 (docs/codes.md 4-4).
-- 새 서버를 켜기 전에 한 번 실행함. @apply를 설정하지 않으면(또는 0이면) 바뀔 건수만 보여 주고,
-- 1이면 옮김. 표에 없는 값이 하나라도 있으면 아무것도 바꾸지 않고 멈춤. 실행법은 backend/README.md 참고.
-- 예전 컬럼은 지우지 않고 feedbacks_old로 남김. analysis_cache는 건드리지 않음.
DROP PROCEDURE IF EXISTS migrate_wear_reviews;

DELIMITER //
CREATE PROCEDURE migrate_wear_reviews()
migrate: BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'feedbacks') THEN
        SELECT 'nothing to migrate' AS result;
        LEAVE migrate;
    END IF;
    -- 옮긴 뒤에 예전 서버를 켜면 빈 feedbacks 컬럼이 다시 생겨 새 서버가 저장하지 못하므로 지움
    IF EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'feedbacks_old')
            AND NOT EXISTS (SELECT 1 FROM wear_reviews WHERE feedbacks <> '') THEN
        IF @apply = 1 THEN
            ALTER TABLE wear_reviews DROP COLUMN feedbacks;
            SELECT 'removed empty feedbacks column' AS result;
        ELSE
            SELECT 'empty feedbacks column will be removed' AS result;
        END IF;
        LEAVE migrate;
    END IF;

    DROP TEMPORARY TABLE IF EXISTS mapped;
    CREATE TEMPORARY TABLE mapped AS
    SELECT w.id, w.inspection_id, w.feedbacks, w.body_parts,
        -- 표에 있는 값인지
        JSON_LENGTH(w.feedbacks) > 0
            AND NOT EXISTS (SELECT 1 FROM JSON_TABLE(w.feedbacks, '$[*]' COLUMNS (v VARCHAR(50) PATH '$')) f
                WHERE f.v IS NULL OR f.v NOT IN ('PRICKLY', 'TICKLISH', 'TIGHT', 'COMFORTABLE'))
            AND NOT (JSON_CONTAINS(w.feedbacks, '"COMFORTABLE"') AND JSON_LENGTH(w.feedbacks) > 1)
            AND NOT (JSON_CONTAINS(w.feedbacks, '"TIGHT"') AND (JSON_LENGTH(w.body_parts) = 0
                OR EXISTS (SELECT 1 FROM JSON_TABLE(w.body_parts, '$[*]' COLUMNS (v VARCHAR(50) PATH '$')) p
                    WHERE p.v IS NULL OR p.v NOT IN ('NECK', 'ARM', 'WAIST')))) AS known,
        IF(JSON_CONTAINS(w.feedbacks, '"COMFORTABLE"'), 'COMFORTABLE', 'UNCOMFORTABLE') AS new_feeling,
        JSON_MERGE_PRESERVE(
            IF(JSON_CONTAINS(w.feedbacks, '"PRICKLY"') OR JSON_CONTAINS(w.feedbacks, '"TICKLISH"'),
                JSON_ARRAY('PRICKLY_TEXTURE'), JSON_ARRAY()),
            IF(JSON_CONTAINS(w.feedbacks, '"TIGHT"') AND JSON_CONTAINS(w.body_parts, '"NECK"'),
                JSON_ARRAY('NECK_TIGHT'), JSON_ARRAY()),
            IF(JSON_CONTAINS(w.feedbacks, '"TIGHT"') AND JSON_CONTAINS(w.body_parts, '"ARM"'),
                JSON_ARRAY('CUFF_TIGHT'), JSON_ARRAY()),
            IF(JSON_CONTAINS(w.feedbacks, '"TIGHT"') AND JSON_CONTAINS(w.body_parts, '"WAIST"'),
                JSON_ARRAY('WAIST_BAND'), JSON_ARRAY())) AS new_discomforts,
        IF(JSON_CONTAINS(w.feedbacks, '"COMFORTABLE"'), '[]', w.body_parts) AS new_body_parts
    FROM wear_reviews w;

    SELECT feedbacks, body_parts, IF(known, new_feeling, 'UNKNOWN') AS to_feeling,
        IF(known, new_discomforts, NULL) AS to_discomforts, IF(known, new_body_parts, NULL) AS to_body_parts,
        COUNT(*) AS cnt
    FROM mapped GROUP BY 1, 2, 3, 4, 5;
    SELECT COUNT(*) AS rows_to_change, COALESCE(SUM(known IS NOT TRUE), 0) AS unknown_rows FROM mapped;

    IF EXISTS (SELECT 1 FROM mapped WHERE known IS NOT TRUE) THEN
        SELECT inspection_id, feedbacks, body_parts FROM mapped WHERE known IS NOT TRUE;
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'unknown values found. nothing changed';
    END IF;
    IF @apply IS NULL OR @apply <> 1 THEN
        SELECT 'preview only. nothing changed' AS result;
        LEAVE migrate;
    END IF;

    -- 새 서버를 먼저 켰다면 컬럼이 이미 있음
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'feeling') THEN
        ALTER TABLE wear_reviews ADD COLUMN feeling VARCHAR(20) NOT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'discomforts') THEN
        ALTER TABLE wear_reviews ADD COLUMN discomforts TEXT NOT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'other_text') THEN
        ALTER TABLE wear_reviews ADD COLUMN other_text TEXT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'other_code') THEN
        ALTER TABLE wear_reviews ADD COLUMN other_code VARCHAR(40) NULL;
    END IF;

    START TRANSACTION;
    UPDATE wear_reviews w JOIN mapped m ON m.id = w.id
    SET w.feeling = m.new_feeling, w.discomforts = m.new_discomforts, w.body_parts = m.new_body_parts;
    COMMIT;
    ALTER TABLE wear_reviews CHANGE COLUMN feedbacks feedbacks_old TEXT NULL;
    SELECT 'migrated' AS result;
END//
DELIMITER ;

CALL migrate_wear_reviews();
DROP PROCEDURE migrate_wear_reviews;
