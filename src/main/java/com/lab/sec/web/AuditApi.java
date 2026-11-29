package com.lab.sec.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 安全审计留痕查询（登录后可看最近 100 条）。 */
@RestController
public class AuditApi {

    private final JdbcTemplate jdbc;

    public AuditApi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/audit")
    public Map<String, Object> recent() {
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT event, username, detail, client_ip, created_at FROM audit_log ORDER BY id DESC LIMIT 100",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("event", rs.getString("event"));
                    m.put("username", rs.getString("username"));
                    m.put("detail", rs.getString("detail"));
                    m.put("clientIp", rs.getString("client_ip"));
                    m.put("at", rs.getTimestamp("created_at").toLocalDateTime().toString());
                    return m;
                });
        return Map.of("ok", true, "total", rows.size(), "items", rows);
    }
}
