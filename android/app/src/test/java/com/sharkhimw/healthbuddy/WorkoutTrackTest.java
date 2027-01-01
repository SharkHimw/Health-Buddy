package com.sharkhimw.healthbuddy;

import org.junit.Test;
import static org.junit.Assert.*;

public class WorkoutTrackTest {
    private void point(WorkoutTrack track, long time, double metres) {
        track.location(time, time, 31 + metres / 111195, 121, 4, 2);
    }

    @Test public void screenOffNeedsNoJavascriptTickToKeepRecording() {
        WorkoutTrack track = new WorkoutTrack(1000);
        for (int i = 0; i <= 600; i++) point(track, 1000L + i * 2000, i * 4);
        assertEquals(1200000, track.elapsed(1201000));
        assertEquals(2.4, track.kilometres(), .001);
        assertEquals(601, track.points.size());
        assertEquals(1, track.points.stream().filter(WorkoutTrack.Point::newSegment).count());
    }

    @Test public void manualPauseExcludesTimeMotionAndDistanceUntilResume() {
        WorkoutTrack track = new WorkoutTrack(1000);
        point(track, 1000, 0);
        point(track, 4000, 6);
        track.pause(5000);
        point(track, 6000, 12);
        track.motion(7000, 9);
        assertFalse(track.hasMotion);
        assertEquals(4000, track.elapsed(605000));
        track.resume(605000);
        track.step(604999);
        track.step(605001);
        assertEquals(1, track.steps);
        point(track, 605010, 400);
        point(track, 608010, 407);
        assertEquals(7010, track.elapsed(608010));
        assertEquals(.013, track.kilometres(), .0001);
        assertTrue(track.points.get(2).newSegment());
    }

    @Test public void rejectedFixAndSignalLossDoNotJoinSegments() {
        WorkoutTrack track = new WorkoutTrack(1000);
        point(track, 1000, 0);
        point(track, 3000, 500);
        assertEquals(1, track.points.size());
        track.checkSignal(19000);
        assertEquals("weak", track.status);
        point(track, 20000, 600);
        track.location(22000, 22000, 31, 121, 40, 1);
        point(track, 23000, 900);
        assertEquals(0, track.kilometres(), 0);
        assertEquals(3, track.points.size());
        assertTrue(track.points.stream().allMatch(WorkoutTrack.Point::newSegment));
    }

    @Test public void accelerometerCountsOnlySustainedSteps() {
        WorkoutTrack track = new WorkoutTrack(5000);
        for (int i = 0; i < 20; i++) track.motion(5000 + i * 200, i % 2 == 0 ? 9 : 12);
        assertEquals(10, track.steps);
    }
}
