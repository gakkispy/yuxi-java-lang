package com.yuxi.common.dto;

import com.yuxi.common.exception.ErrorCode;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standard API response wrapper
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> {
    private int code;
    private String message;
    private T data;
    private LocalDateTime timestamp;

    public static <T> Result<T> success() {
        return success(null);
    }

    public static <T> Result<T> success(T data) {
        return Result.<T>builder()
                .code(200)
                .message("Success")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static <T> Result<T> error(String message) {
        return error(500, message);
    }

    public static <T> Result<T> error(int code, String message) {
        return Result.<T>builder()
                .code(code)
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static <T> Result<T> error(int code, String message, T data) {
        return Result.<T>builder()
                .code(code)
                .message(message)
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @NotNull
    public static <T> Result<T> error(ErrorCode err) {
        return Result.<T>builder()
                .code(err.getCode())
                .message(err.getMessage())
                .timestamp(LocalDateTime.now())
                .build();
    }

    @NotNull
    public static <T> Result<T> error(ErrorCode err, T data) {
        return Result.<T>builder()
                .code(err.getCode())
                .message(err.getMessage())
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public boolean isSuccess() {
        return code >= 200 && code < 300;
    }
}
