/*
 * @Date: 2026-02-03 10:37:17
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-12 10:38:55
 * @FilePath: /Yuxi-Know/java/yuxi-api/src/main/java/com/yuxi/api/common/Status.java
 */
package com.yuxi.api.common;

import java.io.Serializable;

import com.yuxi.common.exception.ErrorCode;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Generic response status for all Dubbo service responses
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Status implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer code;
    private String message;
    
    public static Status success() {
        return new Status(200, "Success");
    }
    
    public static Status success(String message) {
        return new Status(200, message);
    }
    
    public static Status error(Integer code, String message) {
        return new Status(code, message);
    }

    public static Status error(String message) {
        return new Status(500, message);
    }

    public static Status error(ErrorCode errorCode) {
        return new Status(errorCode.getCode(), errorCode.getMessage());
    }
    
    public static Status badRequest(String message) {
        return new Status(400, message);
    }
    
    public static Status unauthorized(String message) {
        return new Status(401, message);
    }
    
    public static Status forbidden(String message) {
        return new Status(403, message);
    }
    
    public static Status notFound(String message) {
        return new Status(404, message);
    }
    
    public static Status internalError(String message) {
        return new Status(500, message);
    }
}
