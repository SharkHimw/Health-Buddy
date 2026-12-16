package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class AvatarService {
    private final Path root;

    public AvatarService(@Value("${app.avatar-directory:./uploads/avatars}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public String save(String userId, MultipartFile file) {
        if (file.isEmpty() || file.getSize() > 3 * 1024 * 1024) {
            throw new IllegalArgumentException("请选择 3MB 以内的 JPG 或 PNG 图片");
        }
        try (var raw = file.getInputStream(); var input = ImageIO.createImageInputStream(raw)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("请选择有效的 JPG 或 PNG 图片");
            var reader = readers.next();
            try {
                var format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
                    throw new IllegalArgumentException("头像只支持 JPG 或 PNG 图片");
                }
                reader.setInput(input);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > 20_000_000L) {
                    throw new IllegalArgumentException("图片尺寸过大，请选择 2000 万像素以内的图片");
                }
                var original = reader.read(0);
                var avatar = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
                var graphics = avatar.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    int size = Math.min(width, height), x = (width - size) / 2, y = (height - size) / 2;
                    graphics.drawImage(original, 0, 0, 512, 512, x, y, x + size, y + size, null);
                } finally { graphics.dispose(); }
                var name = UUID.randomUUID() + ".png";
                var directory = root.resolve(userId);
                Files.createDirectories(directory);
                if (!ImageIO.write(avatar, "png", directory.resolve(name).toFile())) {
                    throw new IOException("PNG encoder unavailable");
                }
                return "/api/avatars/" + userId + "/" + name;
            } finally { reader.dispose(); }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "头像暂时无法保存，请稍后重试");
        }
    }

    void validateOwnedUrl(String userId, String url) {
        if (url == null) return;
        var prefix = "/api/avatars/" + userId + "/";
        if (!url.startsWith(prefix)) throw new IllegalArgumentException("头像地址无效，请重新选择图片");
        resource(userId, url.substring(prefix.length()));
    }

    public Resource resource(String userId, String name) {
        if (!name.matches("[a-f0-9-]{36}\\.png")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "头像不存在");
        }
        var file = root.resolve(userId).resolve(name).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "头像不存在");
        }
        return new FileSystemResource(file);
    }
}
