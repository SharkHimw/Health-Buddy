package com.heathbuddy.model;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PetGrowthTests {
    private PetGrowth history(int count) {
        return PetGrowth.from("2026-12-01", IntStream.rangeClosed(1, count)
                .mapToObj(i -> PetGrowth.Day.of("2026-12-%02d".formatted(i), 1200)).toList());
    }

    @Test void splitMinutesBonusCapAndRetry() {
        var d = "2026-12-01";
        var before = PetGrowth.from(d, List.of(PetGrowth.Day.of(d, 299)));
        var after = PetGrowth.from(d, List.of(PetGrowth.Day.of(d, 300)));
        assertEquals(4, before.total());
        assertEquals(1, after.changeSince(before, d).activity());
        assertEquals(10, after.changeSince(before, d).bonus());
        assertEquals(15, after.total());
        assertEquals(0, after.changeSince(after, d).bonus());
        var capped = PetGrowth.from(d, List.of(PetGrowth.Day.of(d, 86400)));
        assertEquals(30, capped.total());
        assertEquals(15, capped.changeSince(after, d).activity());
        assertEquals(0, capped.changeSince(after, d).bonus());
    }

    @Test void stagesAndRecalculation() {
        assertEquals("baby", history(0).stage());
        assertEquals(1, history(0).level());
        assertEquals("youth", history(5).stage());
        assertEquals(4, history(5).level());
        assertEquals("2026-12-05", history(20).youthAt());
        assertEquals("2026-12-20", history(20).adultAt());
        assertEquals(13, history(20).level());
        assertEquals("adult", history(20).stage());
        assertNull(history(19).adultAt());
        assertEquals(14, history(22).level());
        assertEquals("2026-12-02", Instant.parse("2026-12-01T16:00:00Z")
                .atOffset(PetGrowth.ZONE).toLocalDate().toString());
    }
}
