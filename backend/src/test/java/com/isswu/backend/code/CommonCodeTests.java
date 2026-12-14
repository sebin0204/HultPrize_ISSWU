package com.isswu.backend.code;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 코드의 enum이 docs/codes.md와 어긋나지 않는지 확인함. */
class CommonCodeTests {

    private static final Pattern ROW = Pattern.compile("^\\| `([A-Z_]+)` \\|(.*)\\|$");

    @Test
    void triggerCodesMatchDocument() throws IOException {
        List<String> expected = rows("## 1.", "## 2.");
        List<String> actual = Arrays.stream(TriggerCode.values())
                .map(t -> t.name() + "|" + t.label() + "|" + t.type() + "|"
                        + String.join(", ", t.relatedAxes().stream().map(Enum::name).toList()))
                .toList();

        assertThat(actual).containsExactlyElementsOf(expected);
    }

    @Test
    void otherCodesMatchDocument() throws IOException {
        assertThat(names(AxisCode.values())).containsExactlyElementsOf(codes("## 2.", "## 3."));
        assertThat(names(Verdict.values())).containsExactlyElementsOf(codes("### 3-1.", "### 3-2."));
        assertThat(names(JudgeBasis.values())).containsExactlyElementsOf(codes("### 3-2.", "### 3-3."));
        assertThat(names(EvidenceSource.values())).containsExactlyElementsOf(codes("### 3-3.", "### 3-4."));
        assertThat(names(InspectionSource.values())).containsExactlyElementsOf(codes("### 3-4.", "## 4."));
        assertThat(names(WearFeeling.values())).containsExactlyElementsOf(codes("### 4-1.", "### 4-2."));
        assertThat(names(BodyPart.values())).containsExactlyElementsOf(codes("### 4-3.", "### 4-4."));
    }

    @Test
    void labelsMatchDocument() throws IOException {
        assertThat(Stream.of(AxisCode.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("## 2.", "## 3."));
        assertThat(Stream.of(Verdict.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("### 3-1.", "### 3-2."));
        assertThat(Stream.of(WearFeeling.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("### 4-1.", "### 4-2."));
        assertThat(Stream.of(BodyPart.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("### 4-3.", "### 4-4."));
    }

    @Test
    void discomfortsAreStructureAndSensationCodes() throws IOException {
        List<String> listed = section("### 4-2.", "### 4-3.").stream()
                .filter(line -> line.startsWith("|"))
                .flatMap(line -> Pattern.compile("`([A-Z_]+)`").matcher(line).results())
                .map(match -> match.group(1))
                .toList();

        assertThat(listed).containsExactlyInAnyOrderElementsOf(Arrays.stream(TriggerCode.values())
                .filter(code -> code.type() != TriggerType.MATERIAL)
                .map(Enum::name)
                .toList());
    }

    @Test
    void communityCodesMatchDocument() throws IOException {
        assertThat(Stream.of(GarmentType.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("## 6.", "## 7."));
        assertThat(Stream.of(MaterialFilter.values()).map(c -> c.name() + "|" + c.label()))
                .containsExactlyElementsOf(labels("## 8.", "**옷에 들어간 소재"));
        assertThat(codes("## 7.", "## 8.")).isEmpty(); // 29CM은 숫자로 시작해 표 형식 검사에서 빠짐
    }

    /** 빠지면 후기 탭의 소재 필터가 500이 남. */
    @Test
    void everyMaterialCodeHasMaterialFilter() {
        assertThat(Stream.of(MaterialFilter.values()).map(Enum::name))
                .containsAll(Stream.of(TriggerCode.values())
                        .filter(code -> code.type() == TriggerType.MATERIAL)
                        .map(Enum::name)
                        .toList());
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }

    /** TriggerCode 표를 code|label|type|axes 형태로 읽음. */
    private static List<String> rows(String from, String to) throws IOException {
        List<String> result = new ArrayList<>();
        String type = null;
        for (String line : section(from, to)) {
            if (line.contains("type = `")) {
                type = line.replaceAll(".*type = `([A-Z]+)`.*", "$1");
            }
            Matcher m = ROW.matcher(line);
            if (m.matches()) {
                String[] cells = m.group(2).split("\\|");
                result.add(m.group(1) + "|" + cells[0].trim() + "|" + type + "|" + cells[1].trim());
            }
        }
        return result;
    }

    private static List<String> codes(String from, String to) throws IOException {
        return section(from, to).stream().map(ROW::matcher).filter(Matcher::matches).map(m -> m.group(1)).toList();
    }

    private static List<String> labels(String from, String to) throws IOException {
        return section(from, to).stream()
                .map(ROW::matcher)
                .filter(Matcher::matches)
                .map(m -> m.group(1) + "|" + m.group(2).split("\\|")[0].trim())
                .toList();
    }

    private static List<String> section(String from, String to) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("../docs/codes.md"), StandardCharsets.UTF_8);
        return lines.subList(indexOf(lines, from), indexOf(lines, to));
    }

    private static int indexOf(List<String> lines, String prefix) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                return i;
            }
        }
        throw new IllegalStateException("codes.md에서 찾지 못함: " + prefix);
    }
}
