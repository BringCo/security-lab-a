package com.lab.sec.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 安全行为留痕：登录成功/失败、锁定、注册、改密、登出。 */
@Component
public class Audit {

    private final JdbcTemplate jdbc;

    public Audit(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void log(HttpServletRequest req, String event, String username, String detail) {
        String ip = clientIp(req);
        try {
            jdbc.update("INSERT INTO audit_log(event, username, detail, client_ip) VALUES (?,?,?,?)",
                    event, username, detail, ip);
        } catch (RuntimeException ignored) {
            // 日志失败不影响主流程
        }
    }

    public static String clientIp(HttpServletRequest req) {
        if (req == null) return "-";
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
