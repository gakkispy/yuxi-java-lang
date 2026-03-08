/*
 * @Date: 2026-02-28 10:17:09
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-28 10:46:42
 * @FilePath: /yuxi-java-lang/common/src/main/java/com/yuxi/common/filter/GatewayUserContextFilter.java
 */
package com.yuxi.common.filter;

import java.io.IOException;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.yuxi.common.context.UserHolder;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Bridge user context headers injected by gateway to servlet request attributes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class GatewayUserContextFilter extends OncePerRequestFilter {

    private static final String HEADER_USER_ID = "x-user-id";
    private static final String HEADER_USER_ROLE = "x-user-role";
    private static final String HEADER_USER_NAME = "x-user-name";

    private static final String ATTR_USER_ID = "userId";
    private static final String ATTR_USER_ROLE = "userRole";
    private static final String ATTR_USER_NAME = "username";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        Integer userId = resolveUserId(request);
        if (request.getAttribute(ATTR_USER_ID) == null && userId != null) {
            request.setAttribute(ATTR_USER_ID, userId);
        }

        if (request.getAttribute(ATTR_USER_ROLE) == null) {
            String roleHeader = firstNonBlankHeader(request, HEADER_USER_ROLE);
            if (roleHeader != null) {
                request.setAttribute(ATTR_USER_ROLE, roleHeader);
            }
        }

        if (request.getAttribute(ATTR_USER_NAME) == null) {
            String usernameHeader = firstNonBlankHeader(request, HEADER_USER_NAME);
            if (usernameHeader != null) {
                request.setAttribute(ATTR_USER_NAME, usernameHeader);
            }
        }

        if (userId != null) {
            UserHolder.set(userId.longValue());
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            UserHolder.clear();
        }
    }

    private Integer resolveUserId(HttpServletRequest request) {
        String userIdHeader = firstNonBlankHeader(request, HEADER_USER_ID);
        if (userIdHeader == null) {
            return null;
        }
        try {
            return Integer.valueOf(userIdHeader);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String firstNonBlankHeader(HttpServletRequest request, String... names) {
        for (String name : names) {
            String value = request.getHeader(name);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
