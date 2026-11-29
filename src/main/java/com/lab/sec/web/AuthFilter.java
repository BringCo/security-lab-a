package com.lab.sec.web;

import java.io.IOException;
import java.util.Set;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.lab.sec.util.SecurityProps;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 统一访问控制：
 *   1) 未登录（无会话 / 会话已被 invalidate）访问受保护接口 -> 401（旧凭证重放即走这条）
 *   2) 空闲超时 -> 注销会话并返回 401（不依赖容器扫描周期，按秒精确判定，便于 30 秒演示）
 *   3) 口令过期未改 -> 除改密/登出外一律 403
 */
@Component
@Order(1)
public class AuthFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/register", "/api/login", "/api/health"
    );

    private final SecurityProps props;

    public AuthFilter(SecurityProps props) {
        this.props = props;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {

        String path = req.getRequestURI();
        if (!path.startsWith("/api/") || PUBLIC_PATHS.contains(path)) {
            chain.doFilter(req, resp);
            return;
        }

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("uid") == null) {
            writeJson(resp, 401, "未登录或会话已失效");
            return;
        }

        // 空闲超时（精确到秒）
        long now = System.currentTimeMillis();
        Object last = session.getAttribute("lastAccess");
        long timeoutMs = props.getSessionTimeoutSeconds() * 1000L;
        if (props.isHardened() && last instanceof Long t && now - t > timeoutMs) {
            session.invalidate();
            writeJson(resp, 401, "会话已超时，请重新登录");
            return;
        }
        session.setAttribute("lastAccess", now);

        // 口令过期：只放行改密与登出
        boolean mustChange = Boolean.TRUE.equals(session.getAttribute("mustChange"));
        boolean allowedWhenExpired = path.equals("/api/password/change") || path.equals("/api/logout");
        if (props.isHardened() && mustChange && !allowedWhenExpired) {
            writeJson(resp, 403, "口令已超过 " + props.getPasswordMaxAgeDays() + " 天未修改，请先修改口令");
            return;
        }

        chain.doFilter(req, resp);
    }

    private void writeJson(HttpServletResponse resp, int status, String msg) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"ok\":false,\"error\":\"" + msg + "\"}");
    }
}
