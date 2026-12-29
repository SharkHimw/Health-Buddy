package com.heathbuddy.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Repository
public class ChatBatteryRepository {
    private final JdbcTemplate jdbc;

    public ChatBatteryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Balance(int level, int reserve, int earned) {}

    public Balance balance(String user, LocalDate day) {
        return jdbc.query("""
                SELECT spent, earned, transferred FROM chat_battery_days WHERE user_id=? AND usage_day=?
                """, (rs, row) -> new Balance(100 + rs.getInt(3) - rs.getInt(1),
                rs.getInt(2) - rs.getInt(3), rs.getInt(2)), user, day)
                .stream().findFirst().orElse(new Balance(100, 0, 0));
    }

    public int qualifyingDays(String user, LocalDate day) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM chat_battery_days WHERE user_id=? AND usage_day BETWEEN ? AND ? AND earned>0
                """, Integer.class, user, day.with(DayOfWeek.MONDAY), day);
    }

    private void ensureDay(String user, LocalDate day) {
        jdbc.update("""
                INSERT INTO chat_battery_days (user_id, usage_day) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE user_id=user_id
                """, user, day);
    }

    // 不持有数据库连接等待模型。单账号同日只放行一个请求，进程中断后租约自行失效。
    public boolean begin(String user, LocalDate day, String key, int minimum) {
        ensureDay(user, day);
        return jdbc.update("""
                UPDATE chat_battery_days SET request_key=?, busy_until=UTC_TIMESTAMP(3)+INTERVAL 90 SECOND
                WHERE user_id=? AND usage_day=? AND spent+?<=100+transferred
                  AND (request_key IS NULL OR busy_until<=UTC_TIMESTAMP(3))
                """, key, user, day, minimum) == 1;
    }

    public boolean finish(String user, LocalDate day, String key, int cost) {
        return jdbc.update("""
                UPDATE chat_battery_days SET spent=spent+?, request_key=NULL, busy_until=NULL
                WHERE user_id=? AND usage_day=? AND request_key=? AND spent+?<=100+transferred
                """, cost, user, day, key, cost) == 1;
    }

    public void transfer(String user, LocalDate day) {
        // 未使用的备用电量保留，主电量最多 100%。
        jdbc.update("""
                UPDATE chat_battery_days SET transferred=LEAST(earned,spent)
                WHERE user_id=? AND usage_day=? AND transferred<earned AND transferred<spent
                """, user, day);
    }

    public void reward(String user, LocalDate day) {
        ensureDay(user, day);
        int bonus = qualifyingDays(user, day) == 4 ? 20 : 5;
        jdbc.update("""
                UPDATE chat_battery_days SET earned=? WHERE user_id=? AND usage_day=? AND earned=0
                """, bonus, user, day);
    }
}
