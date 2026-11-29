package com.lab.sec.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UserDao {

    public record User(long id, String username, String passwordHash,
                       LocalDateTime passwordUpdatedAt, int failedCount, LocalDateTime lockedUntil) {

        public boolean isLocked() {
            return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now());
        }
    }

    private static final RowMapper<User> MAPPER = (ResultSet rs, int i) -> new User(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getTimestamp("password_updated_at").toLocalDateTime(),
            rs.getInt("failed_count"),
            rs.getTimestamp("locked_until") == null ? null : rs.getTimestamp("locked_until").toLocalDateTime()
    );

    private final JdbcTemplate jdbc;

    public UserDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public User findByUsername(String username) {
        List<User> list = jdbc.query("SELECT * FROM users WHERE username = ?", MAPPER, username);
        return list.isEmpty() ? null : list.get(0);
    }

    public User findById(long id) {
        List<User> list = jdbc.query("SELECT * FROM users WHERE id = ?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** @return false = 用户名已存在（由数据库唯一约束兜底） */
    public boolean insert(String username, String passwordHash) {
        try {
            jdbc.update("INSERT INTO users(username, password_hash, password_updated_at) VALUES (?,?,?)",
                    username, passwordHash, Timestamp.valueOf(LocalDateTime.now()));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    public void updateFailedCount(long id, int failedCount, LocalDateTime lockedUntil) {
        jdbc.update("UPDATE users SET failed_count = ?, locked_until = ? WHERE id = ?",
                failedCount, lockedUntil == null ? null : Timestamp.valueOf(lockedUntil), id);
    }

    public void updatePassword(long id, String passwordHash) {
        jdbc.update("UPDATE users SET password_hash = ?, password_updated_at = ?, failed_count = 0, locked_until = NULL WHERE id = ?",
                passwordHash, Timestamp.valueOf(LocalDateTime.now()), id);
    }
}
