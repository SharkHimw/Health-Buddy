package com.heathbuddy.repository;

import com.heathbuddy.model.TaskPlan;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** 按用户读写计划，安排明细保存在 MySQL 的 JSON 字段。 */
@Repository
public class PlanRepository {
    private static final String SELECT = "SELECT * FROM task_plans WHERE user_id = ? AND deleted_at IS NULL";
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RowMapper<TaskPlan> row;

    public PlanRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
        this.row = (rs, index) -> {
            String period = rs.getString("period_type");
            LocalDate start = rs.getObject("period_start", LocalDate.class);
            LocalDate end = rs.getObject("period_end", LocalDate.class);
            boolean stage = "stage".equals(period);
            return new TaskPlan(rs.getString("client_plan_key"), rs.getString("title"), period,
                    stage ? null : start, stage ? start : null, stage ? end : null,
                    json.readValue(rs.getString("details"), TaskPlan.Details.class), rs.getInt("revision"));
        };
    }

    public List<TaskPlan> findAll(String userId) {
        return jdbc.query(SELECT + " ORDER BY id", row, userId);
    }

    public record Scheduled(TaskPlan plan, java.time.Instant createdAt) {}

    public List<Scheduled> scheduled(String user, LocalDate day) {
        return jdbc.query(SELECT + """
                 AND period_type IN ('day','week') AND period_start<=? AND period_end>=?
                """, (rs, index) -> new Scheduled(row.mapRow(rs, index),
                rs.getObject("created_at", java.time.LocalDateTime.class).toInstant(java.time.ZoneOffset.UTC)),
                user, day, day);
    }

    public Optional<TaskPlan> findById(String userId, String id) {
        return jdbc.query(SELECT + " AND client_plan_key = ?", row, userId, id).stream().findFirst();
    }

    public void insert(String userId, TaskPlan plan, LocalDate start, LocalDate end) {
        jdbc.update("""
                INSERT INTO task_plans (user_id, client_plan_key, period_type, title, period_start, period_end, details)
                VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE id = id
                """, userId, plan.id(), plan.period(), plan.title(), start, end, json.writeValueAsString(plan.details()));
    }

    public boolean update(String userId, TaskPlan plan, LocalDate start, LocalDate end) {
        int changed = jdbc.update("""
                UPDATE task_plans SET title = ?, period_start = ?, period_end = ?, details = ?, revision = revision + 1
                WHERE user_id = ? AND client_plan_key = ? AND deleted_at IS NULL AND revision = ? AND period_type = ?
                """, plan.title(), start, end, json.writeValueAsString(plan.details()),
                userId, plan.id(), plan.revision(), plan.period());
        return changed != 0;
    }

    public void delete(String userId, String id) {
        jdbc.update("""
                UPDATE task_plans SET deleted_at = UTC_TIMESTAMP(3)
                WHERE user_id = ? AND client_plan_key = ? AND deleted_at IS NULL
                """, userId, id);
    }
}
