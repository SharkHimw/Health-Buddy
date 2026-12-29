package com.heathbuddy.model;

import java.util.List;

/** 只存绘制路线所需的坐标、分段标记和本次的联网底图选择。 */
public record WorkoutRoute(boolean online, List<Point> points) {
    public record Point(Double lat, Double lng, boolean newSegment) {}

    public void validate() {
        if (points == null || points.isEmpty() || points.size() > 50000) {
            throw new IllegalArgumentException("路线应包含 1 至 50000 个定位点");
        }
        for (Point p : points) {
            if (p == null || p.lat() == null || p.lng() == null ||
                    !Double.isFinite(p.lat()) || !Double.isFinite(p.lng()) ||
                    Math.abs(p.lat()) > 90 || Math.abs(p.lng()) > 180) {
                throw new IllegalArgumentException("路线经纬度无效");
            }
        }
        if (!points.getFirst().newSegment()) throw new IllegalArgumentException("路线缺少起点标记");
    }
}
