package com.heathbuddy.repository;

import com.heathbuddy.model.PetProfile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PetRepository {
    private final JdbcTemplate jdbc;

    public PetRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<PetProfile> current(String userId) {
        return jdbc.query("""
                SELECT p.id, s.code, p.nickname, p.level, p.growth_value, p.satiety, p.mood
                FROM user_pets p JOIN pet_species s ON s.id = p.species_id
                WHERE p.user_id = ? AND p.state IN ('ACTIVE','AWAY')
                """, (rs, row) -> new PetProfile(rs.getString("id"), rs.getString("code"),
                rs.getString("nickname"), rs.getInt("level"), rs.getLong("growth_value"),
                rs.getInt("satiety"), rs.getInt("mood")), userId).stream().findFirst();
    }

    public boolean adopt(String userId, String species, String name) {
        return jdbc.update("""
                INSERT INTO user_pets (user_id, species_id, nickname, state, state_settled_at)
                SELECT ?, id, ?, 'ACTIVE', UTC_TIMESTAMP(3) FROM pet_species
                WHERE code = ? AND enabled = 1 AND unlock_rule->>'$.type' = 'STARTER'
                """, userId, name, species) == 1;
    }

    public void rename(String userId, String name) {
        jdbc.update("UPDATE user_pets SET nickname = ? WHERE user_id = ? AND state IN ('ACTIVE','AWAY')", name, userId);
    }
}
