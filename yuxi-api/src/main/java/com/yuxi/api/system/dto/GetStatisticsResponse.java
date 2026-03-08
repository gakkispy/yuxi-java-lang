/*
 * @Date: 2026-02-03 11:01:28
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 16:15:06
 * @FilePath: /java/yuxi-api/src/main/java/com/yuxi/api/system/dto/GetStatisticsResponse.java
 */
package com.yuxi.api.system.dto;

import java.io.Serializable;
import java.util.Map;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class GetStatisticsResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private Long totalUsers;
    private Long totalKnowledgeBases;
    private Long totalFiles;
    private Long totalChats;
    private Long activeTasks;
    private Map<String, Long> serviceRequests;
    private Map<String, Double> serviceAvgLatency;
}
