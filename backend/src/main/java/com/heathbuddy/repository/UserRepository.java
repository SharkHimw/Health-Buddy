package com.heathbuddy.repository;

import com.heathbuddy.model.UserAccount;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;
    private static final String COLUMNS = "id, username, password_hash, nickname, avatar_url, status, created_at";
    private static final RowMapper<UserAccount> MAPPER = (rs, rowNum) -> new UserAccount(
            rs.getString("id"), rs.getString("username"), rs.getString("password_hash"),
            rs.getString("nickname"), rs.getString("avatar_url"), rs.getString("status"),
            rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserAccount> findByUsername(String username) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE username = ?", MAPPER, username)
                .stream().findFirst();
    }

    public Optional<UserAccount> findById(String id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE id = ?", MAPPER, id)
                .stream().findFirst();
    }

    public Optional<UserAccount> findByIdForUpdate(String id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE id = ? FOR UPDATE", MAPPER, id)
                .stream().findFirst();
    }

    public UserAccount insert(String username, String passwordHash, String nickname) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO users (username, password_hash, nickname) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            statement.setString(3, nickname);
            return statement;
        }, keys);
        return findById(keys.getKey().toString()).orElseThrow();
    }

    public UserAccount developmentAccount(String username, String passwordHash) {
        // 唯一键让并发点击共用同一账号；更新不覆盖已编辑的体验资料。
        jdbc.update("""
                INSERT INTO users (username, password_hash, nickname) VALUES (?, ?, '体验用户')
                ON DUPLICATE KEY UPDATE id = id
                """, username, passwordHash);
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE username = ? FOR UPDATE", MAPPER, username)
                .stream().findFirst().orElseThrow();
    }

    public void updateProfile(String id, String nickname, String avatarUrl) {
        jdbc.update("UPDATE users SET nickname = ?, avatar_url = ? WHERE id = ? AND status = 'ACTIVE'", nickname, avatarUrl, id);
    }
}
