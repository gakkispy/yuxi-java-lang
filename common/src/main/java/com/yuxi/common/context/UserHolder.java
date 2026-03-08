/*
 * @Date: 2026-02-12 15:44:15
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-12 15:46:43
 * @FilePath: /Yuxi-Know/java/common/src/main/java/com/yuxi/common/context/UserHolder.java
 */
package com.yuxi.common.context;

/**
 * 用户上下文持有者
 */
public class UserHolder {
    // 使用 Long 或 String，取决于你数据库 userId 的类型
    private static final ThreadLocal<Long> THREAD_LOCAL = new ThreadLocal<>();

    public static void set(Long userId) {
        THREAD_LOCAL.set(userId);
    }

    public static Long get() {
        return THREAD_LOCAL.get();
    }

    /**
     * 必须在请求结束时清理，否则在线程池模式下会导致身份串通或内存泄漏
     */
    public static void clear() {
        THREAD_LOCAL.remove();
    }
}