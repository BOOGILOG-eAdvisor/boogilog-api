package com.boogilog.api.hompy.image;

import com.boogilog.api.common.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "사진")
@RestController
@RequiredArgsConstructor
public class ImageController {

    static final long MAX_BYTES = 5L * 1024 * 1024;
    static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    private final ImageStore store;

    @Operation(summary = "사진 올리기", description = "jpg·png·webp·gif, 5MB까지. 돌려준 url 을 글 본문에 넣어요")
    @PostMapping(value = "/me/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(@RequestHeader("X-User-Id") Long userId,
                                      @RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_EMPTY", "사진 파일을 골라 주세요");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_TOO_LARGE", "사진은 5MB까지 올릴 수 있어요");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        byte[] bytes = file.getBytes();
        if (!TYPES.contains(type) || !looksLikeImage(bytes)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_TYPE", "jpg·png·webp·gif 사진만 올릴 수 있어요");
        }
        long id = store.save(userId, type, bytes);
        return Map.of("id", id, "url", "/images/" + id);
    }

    @Operation(summary = "사진 보기")
    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> get(@PathVariable long id) {
        ImageStore.Image image = store.find(id)
                .orElseThrow(() -> ApiException.notFound("IMAGE_NOT_FOUND", "사진을 찾을 수 없어요"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.bytes());
    }

    /** 파일 앞부분으로 진짜 사진인지 확인 (확장자·Content-Type만 믿지 않음) */
    static boolean looksLikeImage(byte[] b) {
        if (b.length < 12) {
            return false;
        }
        boolean jpeg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8;
        boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        boolean gif = b[0] == 'G' && b[1] == 'I' && b[2] == 'F';
        boolean webp = b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
        return jpeg || png || gif || webp;
    }
}
