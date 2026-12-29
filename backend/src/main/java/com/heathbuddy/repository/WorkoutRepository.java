package com.heathbuddy.repository;

import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.WorkoutRecord;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.model.WorkoutRoute;
import tools.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 读写 MySQL 中的运动记录，按所属用户筛选。 */
@Repository
public class WorkoutRepository {
    private static final String SELECT = """
            SELECT client_record_key, exercise_type, started_at, recorded_at, duration_seconds,
                   distance_km, estimated_calories, created_at, steps, route_json IS NOT NULL AS has_route
            FROM exercise_records WHERE user_id = ? AND deleted_at IS NULL
            """;
    private static final RowMapper<WorkoutRecord> ROW = (rs, row) -> {
        var type = rs.getString("exercise_type").toLowerCase(Locale.ROOT);
        return new WorkoutRecord(rs.getString("client_record_key"), type, "run".equals(type) ? "跑步" : "步行",
                rs.getObject("started_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                rs.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                rs.getInt("duration_seconds"), rs.getObject("distance_km", Double.class),
                rs.getObject("estimated_calories", Double.class),
                rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                null, rs.getObject("steps", Integer.class), rs.getBoolean("has_route"));
    };

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public WorkoutRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Optional<WorkoutRecord> insert(String userId, WorkoutRequest request) {
        jdbc.update("""
                INSERT INTO exercise_records (user_id, client_record_key, exercise_type, started_at, recorded_at,
                    duration_seconds, distance_km, estimated_calories, steps, route_json)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE id = id
                """, userId, request.id(), request.type().toUpperCase(Locale.ROOT),
                LocalDateTime.ofInstant(request.startedAt(), ZoneOffset.UTC),
                LocalDateTime.ofInstant(request.at(), ZoneOffset.UTC), request.elapsedSeconds().intValue(),
                request.distanceKm(), request.estimatedCalories(), request.steps() == null ? null : request.steps().intValue(),
                request.route() == null ? null : json.writeValueAsString(request.route()));
        return jdbc.query(SELECT + " AND client_record_key = ?", ROW, userId, request.id()).stream().findFirst();
    }

    public List<WorkoutRecord> list(String userId, String type) {
        var order = " ORDER BY started_at DESC, id DESC";
        if (type == null) return jdbc.query(SELECT + order, ROW, userId);
        return jdbc.query(SELECT + " AND exercise_type = ?" + order, ROW, userId, type.toUpperCase(Locale.ROOT));
    }

    // 成长结算先锁定当前宠物，避免多设备同时保存或删除时覆盖对方的结果。
    public String lockPet(String userId) {
        return jdbc.query("""
                SELECT DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) FROM user_pets
                WHERE user_id = ? AND state IN ('ACTIVE','AWAY') FOR UPDATE
                """, (rs, row) -> rs.getString(1), userId).stream().findFirst().orElse(null);
    }

    public List<PetGrowth.Day> growthDays(String userId) {
        return jdbc.query("""
                SELECT DATE(DATE_ADD(started_at, INTERVAL 8 HOUR)) AS activity_day,
                       SUM(duration_seconds) AS seconds_total
                FROM exercise_records
                WHERE user_id = ? AND deleted_at IS NULL AND exercise_type IN ('WALK', 'RUN')
                  AND NOT EXISTS (
                    SELECT 1 FROM pet_health_days h
                    WHERE h.user_id=exercise_records.user_id AND h.status='sick'
                      AND h.care_day=DATE(DATE_ADD(exercise_records.started_at, INTERVAL 8 HOUR))
                  )
                GROUP BY activity_day ORDER BY activity_day
                """, (rs, row) -> PetGrowth.Day.of(rs.getString(1), rs.getLong(2)), userId);
    }

    public boolean growthPaused(String userId, String day) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM pet_health_days WHERE user_id=? AND care_day=? AND status='sick')
                """, Boolean.class, userId, day));
    }

    public void updateGrowth(String userId, PetGrowth growth) {
        jdbc.update("""
                UPDATE user_pets SET growth_value = ?, level = ?
                WHERE user_id = ? AND state IN ('ACTIVE','AWAY') AND (growth_value <> ? OR level <> ?)
                """, growth.total(), growth.level(), userId, growth.total(), growth.level());
    }

    public record Completed(java.time.Instant started, String type, int seconds, double km) {}

    public List<Completed> recordedBetween(String user, Instant from, Instant through) {
        return jdbc.query("""
                SELECT started_at, exercise_type, duration_seconds, distance_km FROM exercise_records
                WHERE user_id=? AND deleted_at IS NULL AND recorded_at>=? AND recorded_at<=? AND started_at<=recorded_at
                """, (rs, index) -> new Completed(rs.getObject(1, LocalDateTime.class).toInstant(ZoneOffset.UTC),
                rs.getString(2).toLowerCase(Locale.ROOT), rs.getInt(3), rs.getDouble(4)), user,
                LocalDateTime.ofInstant(from, ZoneOffset.UTC), LocalDateTime.ofInstant(through, ZoneOffset.UTC));
    }

    public record WorkoutSample(String type, long elapsedSeconds, Double distanceKm) {}

    public List<WorkoutSample> recentSamples(String userId, Instant from, Instant through) {
        return jdbc.query("""
                SELECT exercise_type, duration_seconds, distance_km
                FROM exercise_records
                WHERE user_id = ? AND deleted_at IS NULL AND started_at >= ? AND started_at <= ?
                """, (rs, row) -> new WorkoutSample(rs.getString("exercise_type").toLowerCase(Locale.ROOT),
                        rs.getLong("duration_seconds"), rs.getObject("distance_km", Double.class)), userId,
                LocalDateTime.ofInstant(from, ZoneOffset.UTC), LocalDateTime.ofInstant(through, ZoneOffset.UTC));
    }

    public Optional<WorkoutRoute> route(String userId, String id) {
        return jdbc.query("""
                SELECT route_json FROM exercise_records
                WHERE user_id = ? AND client_record_key = ? AND deleted_at IS NULL AND route_json IS NOT NULL
                """, (rs, row) -> json.readValue(rs.getString(1), WorkoutRoute.class), userId, id)
                .stream().findFirst();
    }

    public void remove(String userId, String id) {
        jdbc.update("UPDATE exercise_records SET deleted_at = UTC_TIMESTAMP(3), route_json = NULL " +
                "WHERE user_id = ? AND client_record_key = ? AND deleted_at IS NULL", userId, id);
    }
}
