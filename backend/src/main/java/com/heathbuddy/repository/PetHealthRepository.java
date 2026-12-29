package com.heathbuddy.repository;

import com.heathbuddy.model.PetHealth.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.time.*;
import java.util.Optional;
import java.util.List;
import static com.heathbuddy.model.PetGrowth.ZONE;

@Repository
public class PetHealthRepository {
    public record Day(LocalDate date, Baseline baseline, Care care) {}
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public PetHealthRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public String lockGoose(String user) {
        return jdbc.query("""
                SELECT p.id FROM user_pets p JOIN pet_species s ON s.id=p.species_id
                WHERE p.user_id=? AND p.state IN ('ACTIVE','AWAY') AND s.code='GOOSE' FOR UPDATE OF p
                """, (rs, i) -> rs.getString(1), user).stream().findFirst().orElse(null);
    }

    public List<StatusDay> history(String user) {
        return jdbc.query("""
                SELECT h.care_day, h.status FROM pet_health_days h
                JOIN user_pets p ON p.id=h.pet_id AND p.user_id=h.user_id
                JOIN pet_species s ON s.id=p.species_id
                WHERE h.user_id=? AND p.state IN ('ACTIVE','AWAY') AND s.code='GOOSE'
                ORDER BY h.care_day
                """, (rs, row) -> new StatusDay(rs.getString(1), rs.getString(2)), user);
    }

    public Optional<Day> latest(String pet) {
        return jdbc.query("""
                SELECT care_day, baseline, care FROM pet_health_days
                WHERE pet_id=? ORDER BY care_day DESC LIMIT 1
                """, (rs,i) -> new Day(rs.getObject(1, LocalDate.class),
                json.readValue(rs.getString(2), Baseline.class), json.readValue(rs.getString(3), Care.class)),
                pet).stream().findFirst();
    }

    public Facts facts(String user, LocalDate date) {
        var start = date.atStartOfDay().minusHours(ZONE.getTotalSeconds() / 3600);
        var end = start.plusDays(1);
        var meals = jdbc.query("""
                SELECT eaten_at, shared_with_pet FROM diet_records WHERE user_id=? AND deleted_at IS NULL
                AND recognition_source <> '演示识别' AND eaten_at >= ? AND eaten_at < ? ORDER BY eaten_at
                """, (rs,i) -> new Meal((int)Duration.between(start,rs.getObject(1, LocalDateTime.class)).toMinutes(),
                rs.getBoolean(2)), user, start, end);
        var workouts = jdbc.query("""
                SELECT LOWER(exercise_type),duration_seconds,distance_km FROM exercise_records
                WHERE user_id=? AND deleted_at IS NULL AND started_at >= ? AND started_at < ?
                """, (rs,i) -> new Exercise(rs.getString(1),rs.getInt(2),rs.getDouble(3)),user,start,end);
        return new Facts(meals, workouts);
    }

    public void save(String pet, String user, Day day, Report report) {
        String care = json.writeValueAsString(day.care());
        jdbc.update("""
                INSERT INTO pet_health_days (pet_id,user_id,care_day,status,baseline,care)
                VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE care=?
                """, pet,user,day.date(),day.baseline().status(),json.writeValueAsString(day.baseline()),care,care);
        jdbc.update("""
                UPDATE user_pets SET satiety=?, mood=?, state_settled_at=UTC_TIMESTAMP(3)
                WHERE id=? AND user_id=? AND (satiety<>? OR mood<>?)
                """,report.fullness(),report.mood(),pet,user,report.fullness(),report.mood());
    }
}
