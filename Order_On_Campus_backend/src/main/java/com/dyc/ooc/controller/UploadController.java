package com.dyc.ooc.controller;

import cn.dev33.satoken.util.SaResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 文件上传处理器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/upload")
@Tag(name = "文件上传", description = "图片等文件上传接口")
public class UploadController {

    @Value("${upload.dir}")
    private String uploadDir;

    /** 允许的图片类型 */
    private static final String[] ALLOWED_TYPES = {"image/jpeg", "image/png", "image/webp", "image/gif"};

    /** 文件魔数签名（用于文件内容校验，防止 Content-Type 伪造） */
    private static final Map<String, List<byte[]>> MAGIC_BYTES = new HashMap<>() {{
        put("image/jpeg", Arrays.asList(
            new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}       // JPEG
        ));
        put("image/png", Arrays.asList(
            new byte[]{(byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47}  // PNG
        ));
        put("image/gif", Arrays.asList(
            new byte[]{(byte) 0x47, (byte) 0x49, (byte) 0x46}       // GIF
        ));
        put("image/webp", Arrays.asList(
            new byte[]{(byte) 0x52, (byte) 0x49, (byte) 0x46, (byte) 0x46}  // WEBP (RIFF)
        ));
    }};

    /** 最大文件大小 5MB */
    private static final long MAX_SIZE = 5 * 1024 * 1024;

    @PostMapping
    @Operation(summary = "上传图片", description = "上传图片文件，返回可访问的 URL")
    public SaResult uploadImage(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return SaResult.error("文件不能为空");
        }

        // 校验文件类型（MIME）
        String contentType = file.getContentType();
        if (contentType == null || !isAllowedType(contentType)) {
            return SaResult.error("仅支持 JPG / PNG / WebP / GIF 格式");
        }

        // 校验文件内容（魔数签名，防止 Content-Type 伪造）
        try (InputStream is = file.getInputStream()) {
            byte[] header = new byte[8];
            int read = is.read(header, 0, 8);
            if (read < 3 || !validateMagicBytes(contentType, header)) {
                log.warn("文件魔数校验失败: contentType={}, originalName={}", contentType, file.getOriginalFilename());
                return SaResult.error("文件内容不匹配，请上传有效的图片文件");
            }
        } catch (IOException e) {
            log.error("读取文件头部失败", e);
            return SaResult.error("文件读取失败");
        }

        // 校验文件大小
        if (file.getSize() > MAX_SIZE) {
            return SaResult.error("文件大小不能超过 5MB");
        }

        try {
            // 将上传目录解析为绝对路径，确保不会落入 Tomcat 临时目录
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // 生成唯一文件名
            String originalName = file.getOriginalFilename();
            String ext = originalName != null && originalName.contains(".")
                    ? originalName.substring(originalName.lastIndexOf("."))
                    : ".jpg";
            String filename = UUID.randomUUID().toString().replace("-", "") + ext;

            // 保存文件（使用 Files.copy 避免 StandardMultipartFile.transferTo 的相对路径解析问题）
            Path dest = uploadPath.resolve(filename);
            Files.copy(file.getInputStream(), dest);

            // 构造可访问的 URL
            String url = "/uploads/" + filename;
            log.info("文件上传成功: {} -> {}", originalName, url);

            Map<String, String> result = new HashMap<>();
            result.put("url", url);
            result.put("filename", filename);
            return SaResult.data(result);

        } catch (IOException e) {
            log.error("文件上传失败", e);
            return SaResult.error("上传失败：" + e.getMessage());
        }
    }

    private boolean isAllowedType(String contentType) {
        for (String type : ALLOWED_TYPES) {
            if (type.equals(contentType)) return true;
        }
        return false;
    }

    /**
     * 校验文件魔数签名是否匹配声明的 Content-Type
     */
    private boolean validateMagicBytes(String contentType, byte[] header) {
        List<byte[]> signatures = MAGIC_BYTES.get(contentType);
        if (signatures == null) return false;
        for (byte[] sig : signatures) {
            if (header.length >= sig.length) {
                boolean match = true;
                for (int i = 0; i < sig.length; i++) {
                    if (header[i] != sig[i]) { match = false; break; }
                }
                if (match) return true;
            }
        }
        return false;
    }
}
