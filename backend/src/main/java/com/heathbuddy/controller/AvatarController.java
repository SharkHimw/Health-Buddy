package com.heathbuddy.controller;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.common.Result;
import com.heathbuddy.service.AvatarService;
import com.heathbuddy.service.UserService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 上传头像，及读取当前账号拥有的头像文件。 */
@RestController
public class AvatarController {
    private final UserService users;
    private final AvatarService avatars;

    public AvatarController(UserService users, AvatarService avatars) {
        this.users = users;
        this.avatars = avatars;
    }

    public record UploadResponse(String avatarUrl) {}

    @PostMapping("/api/auth/avatar")
    public Result<UploadResponse> upload(@RequestParam("file") MultipartFile file, Authentication authentication) {
        return Result.ok(new UploadResponse(avatars.save(users.requireUserId(authentication), file)));
    }

    @GetMapping("/api/avatars/{userId}/{name}")
    public ResponseEntity<Resource> read(@PathVariable String userId, @PathVariable String name,
                                         Authentication authentication) {
        if (!users.requireUserId(authentication).equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "无权访问该头像");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(avatars.resource(userId, name));
    }
}
