package com.isswu.backend.inspection;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * 캡처 이미지를 검증해 base64로 바꿈 (F-05). 기준은 docs/api.md 1-3, 2-1과 같음.
 * 이미지는 AI 분석에만 쓰고 저장하지 않음.
 */
final class CaptureImages {

    static final int MAX_IMAGES = 5;
    static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final byte[] JPEG = {(byte) 0xff, (byte) 0xd8, (byte) 0xff};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};

    private CaptureImages() {
    }

    static List<String> toBase64(List<MultipartFile> images) {
        if (images.isEmpty() || images.size() > MAX_IMAGES) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return images.stream().map(CaptureImages::encode).toList();
    }

    private static String encode(MultipartFile image) {
        if (image.isEmpty() || image.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        try {
            byte[] bytes = image.getBytes();
            if (!isSupported(bytes)) {
                throw new ApiException(ErrorCode.INVALID_INPUT);
            }
            return Base64.getEncoder().encodeToString(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException("업로드한 이미지를 읽지 못함", e);
        }
    }

    /** 파일 이름이나 Content-Type은 믿지 않고 내용의 앞부분으로 형식을 확인함. */
    private static boolean isSupported(byte[] bytes) {
        return matches(bytes, 0, PNG)
                || matches(bytes, 0, JPEG)
                || (matches(bytes, 0, RIFF) && matches(bytes, 8, WEBP));
    }

    private static boolean matches(byte[] bytes, int offset, byte[] signature) {
        return bytes.length >= offset + signature.length
                && Arrays.equals(bytes, offset, offset + signature.length, signature, 0, signature.length);
    }
}
