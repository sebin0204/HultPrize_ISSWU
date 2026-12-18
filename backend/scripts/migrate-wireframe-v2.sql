-- 2차 와이어 반영: 착용 후기 memo를 content로, 예전 옷 종류 코드를 새 코드로 옮김 (docs/api.md 1-7, docs/codes.md 6장).
-- 새 서버를 켜기 전에 한 번 실행함. 새 서버를 먼저 켰어도 다시 실행하면 됨. 여러 번 실행해도 됨.
-- @apply를 설정하지 않으면(또는 0이면) 바뀔 건수만 보여 주고, 1이면 옮김.
-- 표에 없는 옷 종류 값이나 500자를 넘는 memo가 하나라도 있으면 아무것도 바꾸지 않고 멈춤. 실행법은 backend/README.md 참고.
-- memo 컬럼은 지우지 않고 그대로 둠 (더 이상 쓰지 않음). analysis_cache는 건드리지 않음.
DROP PROCEDURE IF EXISTS migrate_wireframe_v2;

DELIMITER //
CREATE PROCEDURE migrate_wireframe_v2()
migrate: BEGIN
    DECLARE has_garments INT DEFAULT 0;
    DECLARE has_memo INT DEFAULT 0;
    DECLARE has_content INT DEFAULT 0;
    DECLARE garments_to_change INT DEFAULT 0;
    DECLARE memos_to_copy INT DEFAULT 0;
    DECLARE memos_conflicting INT DEFAULT 0;
    DECLARE memos_too_long INT DEFAULT 0;

    SELECT COUNT(*) INTO has_garments FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'product_garments';
    SELECT COUNT(*) INTO has_memo FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'memo';
    SELECT COUNT(*) INTO has_content FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'wear_reviews' AND column_name = 'content';

    -- 1. 옷 종류. 예전 코드는 새 코드로, 새 코드는 그대로. 그 밖의 값은 NULL로 두어 아래에서 멈춤
    DROP TEMPORARY TABLE IF EXISTS garment_map;
    CREATE TEMPORARY TABLE garment_map (
        id BIGINT PRIMARY KEY, shop VARCHAR(10), product_no BIGINT, old_type VARCHAR(30), new_type VARCHAR(30));
    IF has_garments > 0 THEN
        INSERT INTO garment_map
        SELECT id, shop, product_no, garment_type,
            CASE garment_type
                WHEN 'TSHIRT' THEN 'TOP'
                WHEN 'KNIT' THEN 'TOP'
                WHEN 'SHIRT_BLOUSE' THEN 'TOP'
                WHEN 'SWEATSHIRT_HOODIE' THEN 'TOP'
                WHEN 'PANTS' THEN 'BOTTOM'
                WHEN 'SKIRT' THEN 'BOTTOM'
                WHEN 'TOP' THEN 'TOP'
                WHEN 'BOTTOM' THEN 'BOTTOM'
                WHEN 'DRESS' THEN 'DRESS'
                WHEN 'OUTER' THEN 'OUTER'
                WHEN 'SOCKS' THEN 'SOCKS'
                WHEN 'HAT_GLOVE_SCARF' THEN 'HAT_GLOVE_SCARF'
                WHEN 'OTHER' THEN 'OTHER'
                ELSE NULL
            END
        FROM product_garments;
        SELECT old_type, new_type, COUNT(*) AS cnt FROM garment_map GROUP BY old_type, new_type;
        SELECT COUNT(*) INTO garments_to_change FROM garment_map WHERE new_type IS NULL OR new_type <> old_type;
        IF EXISTS (SELECT 1 FROM garment_map WHERE new_type IS NULL) THEN
            SELECT shop, product_no, old_type FROM garment_map WHERE new_type IS NULL;
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'unknown garment types found. nothing changed';
        END IF;
    END IF;

    -- 2. memo -> content. 이미 content가 있는 후기는 덮어쓰지 않음
    IF has_memo > 0 THEN
        SELECT COUNT(*) INTO memos_too_long FROM wear_reviews WHERE CHAR_LENGTH(memo) > 500;
        IF has_content > 0 THEN
            SELECT COUNT(*) INTO memos_to_copy FROM wear_reviews
                WHERE memo IS NOT NULL AND TRIM(memo) <> '' AND (content IS NULL OR content = '');
            SELECT COUNT(*) INTO memos_conflicting FROM wear_reviews
                WHERE memo IS NOT NULL AND TRIM(memo) <> '' AND content IS NOT NULL AND content <> ''
                    AND content <> memo;
        ELSE
            SELECT COUNT(*) INTO memos_to_copy FROM wear_reviews WHERE memo IS NOT NULL AND TRIM(memo) <> '';
        END IF;
    END IF;

    SELECT garments_to_change AS garments_to_change, memos_to_copy AS memos_to_copy,
        memos_conflicting AS memos_keeping_existing_content, memos_too_long AS memos_over_500;
    IF memos_too_long > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'memo longer than 500 found. nothing changed';
    END IF;
    IF garments_to_change = 0 AND memos_to_copy = 0 THEN
        SELECT 'nothing to migrate' AS result;
        LEAVE migrate;
    END IF;
    IF @apply IS NULL OR @apply <> 1 THEN
        SELECT 'preview only. nothing changed' AS result;
        LEAVE migrate;
    END IF;

    -- 새 서버를 먼저 켰다면 컬럼이 이미 있음
    IF has_memo > 0 AND has_content = 0 THEN
        ALTER TABLE wear_reviews ADD COLUMN content VARCHAR(500) NULL;
    END IF;

    START TRANSACTION;
    IF has_garments > 0 THEN
        UPDATE product_garments g JOIN garment_map m ON m.id = g.id SET g.garment_type = m.new_type;
    END IF;
    IF has_memo > 0 THEN
        UPDATE wear_reviews SET content = memo
            WHERE memo IS NOT NULL AND TRIM(memo) <> '' AND (content IS NULL OR content = '');
    END IF;
    COMMIT;
    SELECT 'migrated' AS result;
END//
DELIMITER ;

CALL migrate_wireframe_v2();
DROP PROCEDURE migrate_wireframe_v2;
