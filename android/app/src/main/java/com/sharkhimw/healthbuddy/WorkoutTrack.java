package com.sharkhimw.healthbuddy;

import java.util.ArrayList;
import java.util.List;

/** All timestamps are monotonic milliseconds since boot, including time asleep. */
final class WorkoutTrack {
    record Point(double lat, double lng, boolean newSegment) {}
    final List<Point> points = new ArrayList<>();
    private long since, accumulated, anchorTime, lastFix, signalTime;
    private double accuracy, metres, baseline;
    private long lastSample, lastPeak;
    private int streak;
    private boolean armed, anchor;
    boolean paused;
    int steps;
    boolean hasMotion;
    String status;

    WorkoutTrack(long now) { resume(now); }

    long elapsed(long now) { return accumulated + (paused ? 0 : now - since); }
    double kilometres() { return metres / 1000; }

    void pause(long now) {
        if (paused) return;
        accumulated = elapsed(now);
        paused = true;
    }

    void resume(long now) {
        since = now;
        paused = false;
        lastSample = lastFix = 0;
        signal("waiting", now);
    }

    void signal(String value, long now) {
        status = value;
        signalTime = now;
        anchor = false;
    }

    void checkSignal(long now) {
        if (!paused && now - signalTime >= 15000 && ("waiting".equals(status) || "tracking".equals(status))) {
            signal("weak", now);
        }
    }

    void location(long now, long time, double lat, double lng, double error, double speed) {
        if (paused || time < since || time <= lastFix || time > now + 1000 || now - time > 10000 ||
                !(Math.abs(lat) <= 90 && Math.abs(lng) <= 180)) return;
        checkSignal(now);
        lastFix = time;
        if (!(error > 0 && error <= 25)) { signal("weak", now); return; }
        status = "tracking";
        signalTime = now;
        boolean first = !anchor || time - anchorTime > 30000;
        if (!first) {
            if (Double.isFinite(speed) && speed < 0.35) { anchorTime = time; return; }
            Point prev = points.get(points.size() - 1);
            double dy = Math.sin(Math.toRadians(lat - prev.lat()) / 2);
            double dx = Math.sin(Math.toRadians(lng - prev.lng()) / 2);
            double h = dy * dy + dx * dx * Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(prev.lat()));
            double delta = 12742000 * Math.asin(Math.sqrt(Math.min(1, h)));
            if (delta < Math.max(3, (accuracy + error) * .35) || delta > (time - anchorTime) * .01 || speed > 10) return;
            metres += delta;
        }
        points.add(new Point(lat, lng, first));
        accuracy = error;
        anchorTime = time;
        anchor = true;
    }

    void step(long time) {
        if (!paused && time >= since) steps++;
    }

    // Same three-peak detector as the browser fallback (steps.js).
    void motion(long time, double magnitude) {
        if (paused || time < since) return;
        hasMotion = true;
        long gap = time - lastSample;
        lastSample = time;
        if (gap > 1000 || gap < 0 || baseline == 0) {
            baseline = magnitude;
            armed = true;
            lastPeak = 0;
            streak = 0;
            return;
        }
        double delta = magnitude - baseline;
        baseline += delta * (1 - Math.exp(-Math.min(gap, 80) / 650.0));
        if (delta < .25) armed = true;
        if (!armed || delta < 1.15) return;
        armed = false;
        long interval = time - lastPeak;
        if (interval < 275) return;
        lastPeak = time;
        streak = interval <= 1200 ? streak + 1 : 1;
        steps += streak == 3 ? 3 : streak > 3 ? 1 : 0;
    }
}
