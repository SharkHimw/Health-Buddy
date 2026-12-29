package com.heathbuddy.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 单日运动规划。区间左闭右开，所有时间均为用户当地零点之后的分钟数。 */
public final class WorkoutPlanner {
    private WorkoutPlanner() {}

    public record Window(int start, int end, int preference) {}
    public record Range(int start, int end) {}
    public record Request(int now, int target, int minimum, int maximum,
                          List<Window> windows, List<Range> occupied) {}
    public record Plan(List<Range> sessions, int minutes, int score) {}
    public record Comparison(Plan optimal, Plan greedy) {}

    private static int capacity(Window w, int maximum) {
        return Math.min(maximum, (w.end - w.start) / 5 * 5);
    }

    public static Comparison compare(Request request) {
        if (request == null || request.now < 0 || request.now >= 1440 ||
                request.target < 1 || request.target > 1440 ||
                request.minimum < 5 || request.maximum > 1440 || request.minimum > request.maximum ||
                request.minimum % 5 != 0 || request.maximum % 5 != 0 ||
                request.windows == null || request.windows.isEmpty() || request.windows.size() > 24 ||
                request.occupied == null || request.occupied.size() > 4096) {
            throw new IllegalArgumentException("请检查目标、单次时长和可运动时间。");
        }
        List<Window> free = freeWindows(request);
        return new Comparison(optimize(free, request), greedy(free, request));
    }

    static List<Window> freeWindows(Request request) {
        var busy = new ArrayList<Range>();
        for (Range range : request.occupied) {
            if (range == null || range.start < 0 || range.start >= range.end || range.end > 1440) {
                throw new IllegalArgumentException("今日安排的时间无效，请刷新时间表。");
            }
        }
        for (var r : request.occupied.stream().sorted(Comparator.comparingInt(Range::start)).toList()) {
            if (busy.isEmpty() || busy.getLast().end < r.start) busy.add(r);
            else {
                Range last = busy.removeLast();
                busy.add(new Range(last.start, Math.max(last.end, r.end)));
            }
        }
        var windows = new ArrayList<>(request.windows);
        for (var w : windows) {
            if (w == null || w.start < 0 || w.start >= w.end || w.end > 1439 ||
                    w.preference < 1 || w.preference > 5) {
                throw new IllegalArgumentException("请选择今天有效的运动时间和偏好。");
            }
        }
        windows.sort(Comparator.comparingInt(Window::start));
        var free = new ArrayList<Window>();
        int previousEnd = 0;
        int index = 0;
        for (var w : windows) {
            if (w.start < previousEnd) throw new IllegalArgumentException("可运动时间不能重叠。");
            previousEnd = w.end;
            int cursor = Math.max(w.start, request.now);
            while (index < busy.size() && busy.get(index).end <= cursor) index++;
            for (int j = index; j < busy.size() && busy.get(j).start < w.end; j++) {
                var block = busy.get(j);
                if (block.start - cursor >= request.minimum) free.add(new Window(cursor, block.start, w.preference));
                cursor = Math.max(cursor, block.end);
            }
            if (w.end - cursor >= request.minimum) free.add(new Window(cursor, w.end, w.preference));
        }
        return free;
    }

    private record State(int count, int score) {
        boolean beats(State other) {
            return other == null || count < other.count || count == other.count && score > other.score;
        }
    }

    // 每一行对应一个空档，只从上一行转移。列按 5 分钟压缩，保留选择用于回溯。
    private static Plan optimize(List<Window> free, Request r) {
        int limit = r.target / 5;
        State[] previous = new State[limit + 1];
        previous[0] = new State(0, 0);
        int[][] choice = new int[free.size()][limit + 1];
        for (int i = 0; i < free.size(); i++) {
            Window w = free.get(i);
            State[] next = previous.clone();
            int max = capacity(w, r.maximum) / 5;
            for (int j = 0; j <= limit; j++) {
                State s = previous[j];
                if (s == null) continue;
                for (int k = r.minimum / 5; k <= max && j + k <= limit; k++) {
                    State candidate = new State(s.count + 1, s.score + k * w.preference);
                    if (candidate.beats(next[j + k])) {
                        next[j + k] = candidate;
                        choice[i][j + k] = k;
                    }
                }
            }
            previous = next;
        }
        int total = limit;
        while (previous[total] == null) total--;
        var sessions = new ArrayList<Range>();
        int remaining = total;
        for (int i = free.size() - 1; i >= 0; i--) {
            int k = choice[i][remaining];
            if (k == 0) continue;
            int start = free.get(i).start;
            sessions.add(new Range(start, start + k * 5));
            remaining -= k;
        }
        return new Plan(List.copyOf(sessions.reversed()), total * 5, previous[total].score);
    }

    private static Plan greedy(List<Window> free, Request r) {
        var ordered = new ArrayList<>(free);
        ordered.sort(Comparator.comparingInt((Window w) -> capacity(w, r.maximum)).reversed());
        int total = 0, score = 0;
        var sessions = new ArrayList<Range>();
        for (var w : ordered) {
            int duration = Math.min(capacity(w, r.maximum), (r.target - total) / 5 * 5);
            if (duration < r.minimum) break;
            sessions.add(new Range(w.start, w.start + duration));
            total += duration;
            score += duration / 5 * w.preference;
        }
        sessions.sort(Comparator.comparingInt(Range::start));
        return new Plan(sessions, total, score);
    }
}
