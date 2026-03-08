/*
 * @Date: 2026-02-12 15:35:55
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-12 15:47:05
 * @FilePath: /Yuxi-Know/java/common/src/main/java/com/yuxi/common/filter/UserContextFilter.java
 */
package com.yuxi.common.filter;

import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.common.extension.Activate;
import org.apache.dubbo.rpc.Filter;
import org.apache.dubbo.rpc.Invocation;
import org.apache.dubbo.rpc.Invoker;
import org.apache.dubbo.rpc.Result;
import org.apache.dubbo.rpc.RpcException;

import com.yuxi.common.context.UserHolder;

@Activate(group = {CommonConstants.CONSUMER, CommonConstants.PROVIDER})
public class UserContextFilter implements Filter {

    private static final String ATTACHMENT_USER_ID = "x-user-id";

    @Override
    public Result invoke(Invoker<?> invoker, Invocation invocation) throws RpcException {
        // 获取当前是 消费端 还是 服务端
        String side = invoker.getUrl().getParameter(CommonConstants.SIDE_KEY);

        if (CommonConstants.CONSUMER_SIDE.equals(side)) {
            // 1. Consumer 端逻辑：从当前线程获取 userId 并存入 Attachment
            // 假设你网关解析出的 userId 存在 UserHolder 这个 ThreadLocal 中
            Long userId = UserHolder.get(); 
            if (userId != null) {
                String userIdValue = String.valueOf(userId);
                invocation.setAttachment(ATTACHMENT_USER_ID, userIdValue);
            }
        } else {
            // 2. Provider 端逻辑：从 Attachment 中取出 userId 并存入当前线程
            String userIdStr = invocation.getAttachment(ATTACHMENT_USER_ID);
            if (userIdStr != null) {
                try {
                    Long userId = Long.valueOf(userIdStr);
                    UserHolder.set(userId);
                } catch (NumberFormatException e) {
                    // 处理转换异常，例如记录日志
                }
            }
        }

        try {
            return invoker.invoke(invocation);
        } finally {
            // 务必清理 ThreadLocal，防止 OOM 和内存泄露
            if (CommonConstants.PROVIDER_SIDE.equals(side)) {
                UserHolder.clear();
            }
        }
    }
}