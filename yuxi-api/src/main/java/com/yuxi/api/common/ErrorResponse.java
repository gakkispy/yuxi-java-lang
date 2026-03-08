package com.yuxi.api.common;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Common error response
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer code;
    private String message;
    private String detail;
    private LocalDateTime timestamp;
    
    public static ErrorResponse of(Integer code, String message, String detail) {
        return new ErrorResponse(code, message, detail, LocalDateTime.now());
    }
}
