package com.lab.sec.web;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lab.sec.dao.MessageDao;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 留言板：本模块只提供可运行的配套业务（老师要求系统有登录 + 留言功能）。
 * 输入过滤 / 输出转义 / 注入拦截属于 B 子任务组，这里不做，用于对照演示。
 */
@RestController
@RequestMapping("/api")
public class MessageApi {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MessageDao messageDao;

    public MessageApi(MessageDao messageDao) {
        this.messageDao = messageDao;
    }

    @GetMapping("/messages")
    public ResponseEntity<?> list() {
        List<Map<String, Object>> rows = messageDao.findAll().stream().map(m -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", m.id());
            r.put("username", m.username());
            r.put("content", m.content());
            r.put("createdAt", m.createdAt().format(FMT));
            return r;
        }).toList();
        return ResponseEntity.ok(Map.of("ok", true, "items", rows));
    }

    @PostMapping("/messages")
    public ResponseEntity<?> post(@RequestBody Map<String, String> body, HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("uid") == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("ok", false, "error", "未登录或会话已失效"));
        }
        String content = body.get("content");
        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", "留言内容不能为空"));
        }
        if (content.length() > 2000) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", "留言不得超过 2000 字"));
        }
        long uid = (Long) session.getAttribute("uid");
        String uname = (String) session.getAttribute("uname");
        messageDao.insert(uid, uname, content);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ok", true));
    }
}
