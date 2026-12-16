package com.heathbuddy.repository;

import com.heathbuddy.model.MealRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/** 读写当前用户的饮食记录，并转换食物明细 JSON。 */
@Repository
public class MealRepository {
    private static final String SELECT = "SELECT * FROM diet_records WHERE user_id = ? AND deleted_at IS NULL";
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RowMapper<MealRecord> row;

    public MealRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
        var foodList = json.getTypeFactory().constructCollectionType(List.class, MealRecord.Food.class);
        this.row = (rs, index) -> new MealRecord(rs.getString("client_record_key"),
                rs.getObject("eaten_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                json.readValue(rs.getString("confirmed_foods"), foodList),
                rs.getObject("estimated_calories", Double.class), rs.getString("recognition_source"),
                rs.getBoolean("shared_with_pet"));
    }

    public List<MealRecord> findAll(String userId) {
        return jdbc.query(SELECT + " ORDER BY eaten_at DESC, id DESC", row, userId);
    }

    public Optional<MealRecord> findById(String userId, String id) {
        return jdbc.query(SELECT + " AND client_record_key = ?", row, userId, id).stream().findFirst();
    }

    public void insert(String userId, MealRecord meal) {
        jdbc.update("""
                INSERT INTO diet_records (user_id, client_record_key, eaten_at, confirmed_foods,
                    estimated_calories, recognition_source, shared_with_pet)
                VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE id = id
                """, userId, meal.id(), LocalDateTime.ofInstant(meal.at(), ZoneOffset.UTC),
                json.writeValueAsString(meal.items()), meal.estimatedCalories(), meal.source(), meal.sharedWithPet());
    }

    public void delete(String userId, String id) {
        jdbc.update("""
                UPDATE diet_records SET deleted_at = UTC_TIMESTAMP(3)
                WHERE user_id = ? AND client_record_key = ? AND deleted_at IS NULL
                """, userId, id);
    }
}
