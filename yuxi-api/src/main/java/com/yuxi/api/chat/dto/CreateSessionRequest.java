/*
 * @Date: 2026-02-03 10:48:11
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 16:51:20
 * @FilePath: /java/yuxi-api/src/main/java/com/yuxi/api/chat/dto/CreateSessionRequest.java
 */
package com.yuxi.api.chat.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class CreateSessionRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String userId;
    private String agentId;
    private String title;
    private Map<String, String> config;
}
