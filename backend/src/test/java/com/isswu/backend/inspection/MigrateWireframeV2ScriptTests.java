package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * scripts/migrate-wireframe-v2.sql을 로컬 Docker MySQL의 임시 DB에서 실행해 봄. MySQL 전용 문법(저장 프로시저)이라 H2로는
 * 확인할 수 없음. Docker나 MySQL 컨테이너가 없으면 건너뜀. 실제 DB는 건드리지 않음.
 */
class MigrateWireframeV2ScriptTests {

    private final String database = "isswu_migrate_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    private record Result(int exitCode, String output) {
    }

    @BeforeEach
    void createDatabase() {
        assumeTrue(mysql("", "SELECT 1").exitCode() == 0, "Docker MySQL 컨테이너가 없어 건너뜀");
        assertThat(mysql("", "CREATE DATABASE " + database + " CHARACTER SET utf8mb4").exitCode()).isZero();
        run("""
                CREATE TABLE wear_reviews (id BIGINT AUTO_INCREMENT PRIMARY KEY, memo TEXT NULL);
                CREATE TABLE product_garments (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, shop VARCHAR(10) NOT NULL,
                    product_no BIGINT NOT NULL, garment_type VARCHAR(30) NOT NULL);
                INSERT INTO product_garments (shop, product_no, garment_type) VALUES
                    ('29CM', 1, 'TSHIRT'), ('29CM', 2, 'KNIT'), ('29CM', 3, 'SHIRT_BLOUSE'),
                    ('29CM', 4, 'SWEATSHIRT_HOODIE'), ('29CM', 5, 'PANTS'), ('29CM', 6, 'SKIRT'),
                    ('29CM', 7, 'DRESS'), ('29CM', 8, 'OUTER'), ('29CM', 9, 'OTHER'), ('29CM', 10, 'SOCKS');
                INSERT INTO wear_reviews (memo) VALUES ('목 뒤가 따가워요'), (NULL), ('   '), ('편했어요');
                """);
    }

    @AfterEach
    void dropDatabase() {
        mysql("", "DROP DATABASE IF EXISTS " + database);
    }

    @Test
    void previewChangesNothing() {
        Result preview = migrate(0);

        assertThat(preview.exitCode()).isZero();
        assertThat(preview.output()).contains("preview only", "garments_to_change", "memos_to_copy");
        assertThat(garments()).containsExactly(
                "TSHIRT", "KNIT", "SHIRT_BLOUSE", "SWEATSHIRT_HOODIE", "PANTS", "SKIRT", "DRESS", "OUTER", "OTHER", "SOCKS");
        assertThat(columns()).doesNotContain("content");
    }

    @Test
    void migratesOldValuesAndIsRepeatable() {
        Result applied = migrate(1);

        assertThat(applied.exitCode()).isZero();
        assertThat(applied.output()).contains("migrated");
        assertThat(garments()).containsExactly(
                "TOP", "TOP", "TOP", "TOP", "BOTTOM", "BOTTOM", "DRESS", "OUTER", "OTHER", "SOCKS");
        // 비어 있지 않은 memo만 content로 복사하고 memo는 그대로 둠
        assertThat(query("SELECT IFNULL(content, '-') FROM wear_reviews ORDER BY id"))
                .containsExactly("목 뒤가 따가워요", "-", "-", "편했어요");
        assertThat(query("SELECT CONCAT('[', IFNULL(memo, '-'), ']') FROM wear_reviews ORDER BY id"))
                .containsExactly("[목 뒤가 따가워요]", "[-]", "[   ]", "[편했어요]");

        Result again = migrate(1);
        assertThat(again.exitCode()).isZero();
        assertThat(again.output()).contains("nothing to migrate");
    }

    @Test
    void keepsExistingContentAndWorksWhenServerAlreadyAddedColumn() {
        run("ALTER TABLE wear_reviews ADD COLUMN content VARCHAR(500) NULL;"
                + "UPDATE wear_reviews SET content = '새로 쓴 후기' WHERE id = 1;");

        Result applied = migrate(1);

        assertThat(applied.exitCode()).isZero();
        assertThat(query("SELECT IFNULL(content, '-') FROM wear_reviews ORDER BY id"))
                .containsExactly("새로 쓴 후기", "-", "-", "편했어요");
    }

    @Test
    void stopsWithoutChangingAnythingOnUnknownGarmentType() {
        run("INSERT INTO product_garments (shop, product_no, garment_type) VALUES ('29CM', 11, 'HAT');");

        Result applied = migrate(1);

        assertThat(applied.exitCode()).isNotZero();
        assertThat(applied.output()).contains("unknown garment types found. nothing changed").contains("HAT");
        assertThat(garments()).containsExactly(
                "TSHIRT", "KNIT", "SHIRT_BLOUSE", "SWEATSHIRT_HOODIE", "PANTS", "SKIRT", "DRESS", "OUTER", "OTHER",
                "SOCKS", "HAT");
        assertThat(columns()).doesNotContain("content");
        // 미리보기에서도 같은 값에서 멈춤
        assertThat(migrate(0).exitCode()).isNotZero();
    }

    @Test
    void stopsWithoutChangingAnythingOnTooLongMemo() {
        run("INSERT INTO wear_reviews (memo) VALUES (REPEAT('가', 501));");

        Result applied = migrate(1);

        assertThat(applied.exitCode()).isNotZero();
        assertThat(applied.output()).contains("memo longer than 500 found. nothing changed");
        assertThat(garments().get(0)).isEqualTo("TSHIRT");
        assertThat(columns()).doesNotContain("content");
    }

    private Result migrate(int apply) {
        try {
            String script = Files.readAllLines(Path.of("scripts/migrate-wireframe-v2.sql"), StandardCharsets.UTF_8)
                    .stream()
                    .filter(line -> !line.stripLeading().startsWith("--"))
                    .collect(Collectors.joining("\n"));
            return mysql(database, "SET @apply = " + apply + ";\n" + script);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void run(String sql) {
        Result result = mysql(database, sql);
        assertThat(result.exitCode()).as(result.output()).isZero();
    }

    private List<String> garments() {
        return query("SELECT garment_type FROM product_garments ORDER BY id");
    }

    private List<String> columns() {
        return query("SELECT column_name FROM information_schema.columns WHERE table_schema = '" + database
                + "' AND table_name = 'wear_reviews'");
    }

    private List<String> query(String sql) {
        Result result = mysql(database, sql, "-N");
        assertThat(result.exitCode()).as(result.output()).isZero();
        return result.output().lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }

    /** 컨테이너 안의 mysql을 루트로 실행하고 SQL은 표준 입력으로 넘김. */
    private static Result mysql(String db, String sql, String... options) {
        String command = "MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot --default-character-set=utf8mb4 "
                + String.join(" ", options) + " " + db;
        try {
            Process process = new ProcessBuilder("docker", "compose", "exec", "-T", "mysql", "sh", "-c", command)
                    .redirectErrorStream(true)
                    .start();
            process.getOutputStream().write(sql.getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().close();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return new Result(-1, "시간 초과");
            }
            return new Result(process.exitValue(), output);
        } catch (IOException e) {
            return new Result(-1, e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-1, "중단됨");
        }
    }
}
