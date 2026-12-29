package com.heathbuddy.service;

import com.heathbuddy.service.WorkoutPlanner.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class WorkoutPlannerTests {
    @Test void example() {
        var windows = List.of(new Window(750,765,1), new Window(1020,1045,5),
                new Window(1140,1160,4), new Window(1260,1290,3));
        var result = WorkoutPlanner.compare(new Request(660,45,15,30, windows, List.of()));
        assertEquals(new Plan(List.of(new Range(1020,1045), new Range(1140,1160)),45,41), result.optimal());
        assertEquals(new Plan(List.of(new Range(1020,1035), new Range(1260,1290)),45,33), result.greedy());
    }

    @Test void mergeClipAndPartial() {
        var windows = List.of(new Window(60,240,3));
        var occupied = List.of(new Range(175,200), new Range(0,80), new Range(130,180),
                new Range(200,210), new Range(225,1440));
        var result = WorkoutPlanner.compare(new Request(108,47,15,30,windows,occupied));
        assertEquals(new Plan(List.of(new Range(108,128),new Range(210,225)),35,21), result.optimal());
        assertEquals(0, WorkoutPlanner.compare(new Request(218,45,15,30,windows,occupied)).optimal().minutes());
        assertThrows(IllegalArgumentException.class, () -> WorkoutPlanner.compare(new Request(0,45,15,30,
                List.of(new Window(60,100,1),new Window(99,120,2)),List.of())));
    }

    // 小规模穷举作为独立参照，先比较分钟数，再比较次数，最后比较偏好。
    private long brute(List<Window> windows, int i, int left) {
        if (i == windows.size()) return 0;
        var w = windows.get(i);
        long best = brute(windows, i + 1, left);
        for (int k = 15; k <= Math.min(left, w.end()-w.start()); k += 5) {
            best = Math.max(best, k*10000L - 100 + k/5*w.preference() + brute(windows,i+1,left-k));
        }
        return best;
    }

    @Test void matchesExhaustiveSearch() {
        var random = new Random(29);
        for (int trial = 0; trial < 250; trial++) {
            List<Window> windows = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                int start = 60 * i;
                windows.add(new Window(start,start + 5 + random.nextInt(26),1 + random.nextInt(5)));
            }
            int target = 1 + random.nextInt(92);
            Plan p = WorkoutPlanner.compare(new Request(0,target,15,30,windows,List.of())).optimal();
            assertEquals(brute(windows,0,target), p.minutes()*10000L - p.sessions().size()*100 + p.score());
            assertEquals(p.minutes(),p.sessions().stream().mapToInt(r -> r.end()-r.start()).sum());
        }
    }
}
