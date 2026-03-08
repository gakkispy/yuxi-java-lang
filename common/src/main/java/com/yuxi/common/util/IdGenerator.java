package com.yuxi.common.util;

import cn.hutool.core.util.IdUtil;

/**
 * ID generation utilities
 */
public class IdGenerator {
    
    /**
     * Generate UUID without dashes
     */
    public static String uuid() {
        return IdUtil.simpleUUID();
    }

    /**
     * Generate snowflake ID
     */
    public static long snowflakeId() {
        return IdUtil.getSnowflakeNextId();
    }

    /**
     * Generate snowflake ID as string
     */
    public static String snowflakeIdStr() {
        return String.valueOf(snowflakeId());
    }
}
