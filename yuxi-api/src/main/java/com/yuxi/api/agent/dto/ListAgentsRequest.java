/*
 * @Date: 2026-02-03 11:10:43
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-06 09:24:23
 * @FilePath: /java/yuxi-api/src/main/java/com/yuxi/api/agent/dto/ListAgentsRequest.java
 */
package com.yuxi.api.agent.dto;

import java.io.Serializable;

import lombok.Builder;
import lombok.Data;

/**
 * List Agents Request
 */
@Data
@Builder
public class ListAgentsRequest implements Serializable {
    private static final long serialVersionUID = 1L;
}
