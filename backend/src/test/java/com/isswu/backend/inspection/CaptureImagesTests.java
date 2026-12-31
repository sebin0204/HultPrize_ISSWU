package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class CaptureImagesTests {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 1};
    private static final byte[] JPEG = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 1};

    @Test
    void encodesSupportedFormatsInOrder() {
        List<String> encoded = CaptureImages.toBase64(List.of(file(PNG), file(JPEG), file(WEBP)));

        assertThat(encoded)
                .map(Base64.getDecoder()::decode)
                .containsExactly(PNG, JPEG, WEBP);
    }

    @Test
    void acceptsFiveImagesOfEightMegabytes() {
        byte[] largest = Arrays.copyOf(PNG, 8 * 1024 * 1024);

        assertThat(CaptureImages.toBase64(Collections.nCopies(5, file(largest)))).hasSize(5);
    }

    @Test
    void explainsWrongCount() {
        assertInvalid(List.of(), CaptureImages.COUNT_MESSAGE);
        assertInvalid(Collections.nCopies(6, file(PNG)), CaptureImages.COUNT_MESSAGE);
    }

    @Test
    void explainsTooLargeImage() {
        assertInvalid(List.of(file(Arrays.copyOf(PNG, 8 * 1024 * 1024 + 1))), CaptureImages.TOO_LARGE_MESSAGE);
        // 한 장만 커도 전체를 거절하고 그 장의 원인을 알려 줌
        assertInvalid(
                List.of(file(PNG), file(Arrays.copyOf(PNG, 8 * 1024 * 1024 + 1))), CaptureImages.TOO_LARGE_MESSAGE);
    }

    @Test
    void explainsEmptyFileAsFormatProblem() {
        assertInvalid(List.of(file(PNG), file(new byte[0])), CaptureImages.FORMAT_MESSAGE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GIF89a", "\0\0\0\u0018ftypheic", "RIFF\0\0\0\0WAVE", "plain text", "RIFF"})
    void rejectsOtherFormatsEvenWithImageName(String content) {
        assertInvalid(List.of(file(content.getBytes())), CaptureImages.FORMAT_MESSAGE);
    }

    private static MultipartFile file(byte[] content) {
        return new MockMultipartFile("images", "capture.png", "image/png", content);
    }

    private static void assertInvalid(List<MultipartFile> images, String message) {
        assertThatThrownBy(() -> CaptureImages.toBase64(images)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.INVALID_INPUT);
            assertThat(e.getMessage()).isEqualTo(message);
        });
    }
}
