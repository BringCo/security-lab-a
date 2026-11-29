package com.lab.sec.dao;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MessageDao {

    public record Message(long id, String username, String content, LocalDateTime createdAt) {}

    private final JdbcTemplate jdbc;

    public MessageDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long userId, String username, String content) {
        jdbc.update("INSERT INTO messages(user_id, username, content) VALUES (?,?,?)",
                userId, username, content);
    }

    public List<Message> findAll() {
        return jdbc.query("SELECT id, username, content, created_at FROM messages ORDER BY id DESC LIMIT 200",
                (rs, i) -> new Message(rs.getLong("id"), rs.getString("username"),
                        rs.getString("content"), rs.getTimestamp("created_at").toLocalDateTime()));
    }
}
