package com.heathbuddy.common;

import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataAccessException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> fileTooLarge() {
        return ResponseEntity.status(413).body(new Result<>(413, "请选择 3MB 以内的头像图片", null));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Result<Void>> apiError(ApiException exception) {
        return ResponseEntity.status(exception.status())
                .body(new Result<>(exception.status().value(), exception.getMessage(), null));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Result<Void>> databaseUnavailable() {
        return ResponseEntity.status(503).body(new Result<>(503, "暂时无法访问用户数据库，请稍后重试", null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Result<Void>> invalidRecord(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new Result<>(400, exception.getMessage(), null));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> invalidJson() {
        return ResponseEntity.badRequest().body(new Result<>(400, "请求格式不正确，请检查提交的字段", null));
    }
}
