package com.sharkhimw.healthbuddy;

import android.Manifest;
import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.*;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.*;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import java.util.Locale;

/** The service and bridge share the app's main looper. No GPS events depend on WebView timers. */
public final class WorkoutService extends Service implements LocationListener, SensorEventListener {
    private static final String CHANNEL = "workout_live";
    private static final int ID = 2103;
    private static WorkoutService current;
    private static PluginCall starting;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final WorkoutTrack track = new WorkoutTrack(SystemClock.elapsedRealtime());
    private String owner, startedAt, type;
    private boolean locationEnabled, online, usingGps;
    private SensorManager sensors;
    private LocationManager locations;
    private NotificationManager notifications;
    private PowerManager.WakeLock cpu;

    static void command(Context context, PluginCall call) {
        String action = call.getString("action", "read");
        String owner = call.getString("owner", "");
        if (owner.isEmpty()) { call.reject("缺少运动账号"); return; }
        if (current != null && !owner.equals(current.owner)) {
            if ("restore".equals(action)) current.shutdown();
            else { call.reject("当前账号不匹配"); return; }
        }
        if ("start".equals(action)) {
            if (current != null || starting != null) { call.reject("已有运动正在记录"); return; }
            starting = call;
            try {
                context.startForegroundService(new Intent(context, WorkoutService.class));
            } catch (RuntimeException blocked) {
                starting = null;
                call.reject("系统未允许运动服务启动");
            }
            return;
        }
        if (current == null) { call.resolve(new JSObject().put("missing", true)); return; }
        WorkoutService service = current;
        if (!"restore".equals(action) && !service.startedAt.equals(call.getString("startedAt"))) {
            call.reject("本次运动已结束"); return;
        }
        long now = SystemClock.elapsedRealtime();
        if (!call.getBoolean("locationEnabled", true) && service.locationEnabled) {
            service.locationEnabled = false;
            if (service.locations != null) service.locations.removeUpdates(service);
            service.track.signal("off", now);
        }
        if ("pause".equals(action) && !service.track.paused) {
            service.track.pause(now);
            service.detach();
            service.publish();
        } else if ("resume".equals(action) && service.track.paused) {
            service.track.resume(now);
            service.attach();
            service.publish();
        }
        JSObject data = service.snapshot(call.getInt("offset", 0));
        if ("finish".equals(action)) service.shutdown();
        call.resolve(data);
    }

    private boolean allowed(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        PluginCall call = starting;
        starting = null;
        if (call == null) {
            if (current == null) stopSelf();
            return START_NOT_STICKY;
        }
        owner = call.getString("owner");
        startedAt = call.getString("startedAt");
        type = call.getString("type", "walk");
        locationEnabled = call.getBoolean("locationEnabled", false);
        online = call.getBoolean("online", false);
        sensors = getSystemService(SensorManager.class);
        locations = getSystemService(LocationManager.class);
        notifications = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "运动实时信息", NotificationManager.IMPORTANCE_LOW);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.setShowBadge(false);
        notifications.createNotificationChannel(channel);
        usingGps = locationEnabled && allowed(Manifest.permission.ACCESS_FINE_LOCATION) &&
                locations != null && locations.isProviderEnabled(LocationManager.GPS_PROVIDER);
        int types = usingGps ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0;
        if (Build.VERSION.SDK_INT >= 34 && allowed(Manifest.permission.ACTIVITY_RECOGNITION)) {
            types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH;
        }
        try {
            if (Build.VERSION.SDK_INT >= 34 && types == 0) throw new SecurityException();
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, notification(), types);
            else startForeground(ID, notification());
            current = this;
            attach();
            call.resolve(snapshot(0));
        } catch (RuntimeException unavailable) {
            shutdown();
            call.reject("请开启定位或允许身体活动权限，以便锁屏记录运动");
        }
        return START_NOT_STICKY;
    }

    private void attach() {
        long now = SystemClock.elapsedRealtime();
        if (!locationEnabled) track.signal("off", now);
        else if (!allowed(Manifest.permission.ACCESS_FINE_LOCATION)) track.signal("denied", now);
        else if (!usingGps) track.signal("disabled", now);
        else {
            try {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper());
            } catch (SecurityException denied) { track.signal("denied", now); }
            catch (IllegalArgumentException unavailable) { track.signal("unavailable", now); }
        }

        // A wake-up step detector works with the display off without keeping the CPU awake.
        boolean detector = false;
        if (Build.VERSION.SDK_INT < 29 || allowed(Manifest.permission.ACTIVITY_RECOGNITION)) {
            Sensor step = sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR, true);
            if (step != null) detector = sensors.registerListener(this, step, SensorManager.SENSOR_DELAY_NORMAL);
        }
        if (detector) track.hasMotion = true;
        else {
            Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accelerometer != null && sensors.registerListener(this, accelerometer, 40000)) {
                cpu = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HealthBuddy:Workout");
                cpu.setReferenceCounted(false);
                renewLock.run();
            }
        }
        main.postDelayed(refresh, 5000);
    }

    private final Runnable renewLock = new Runnable() {
        public void run() {
            cpu.acquire(30 * 60_000L);
            main.postDelayed(this, 25 * 60_000L);
        }
    };

    private final Runnable refresh = new Runnable() {
        public void run() {
            track.checkSignal(SystemClock.elapsedRealtime());
            publish();
            main.postDelayed(this, 5000);
        }
    };

    private void detach() {
        main.removeCallbacksAndMessages(null);
        if (locations != null) locations.removeUpdates(this);
        if (sensors != null) sensors.unregisterListener(this);
        if (cpu != null && cpu.isHeld()) cpu.release();
        cpu = null;
    }

    private Notification notification() {
        long elapsed = track.elapsed(SystemClock.elapsedRealtime());
        String label = "run".equals(type) ? "户外跑步" : "户外步行";
        String distance = track.points.isEmpty() ? "未定位" : String.format(Locale.CHINA, "%.2f 公里", track.kilometres());
        String steps = track.hasMotion ? track.steps + " 步" : "等待计步";
        String metrics = (locationEnabled ? distance + "  ·  " : "") + steps;
        if (track.kilometres() > 0) {
            long pace = Math.round(elapsed / 1000.0 / track.kilometres());
            metrics += String.format(Locale.CHINA, "  ·  %d′%02d″/公里", pace / 60, pace % 60);
        }
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_workout)
                .setContentIntent(PendingIntent.getActivity(this, ID, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setOngoing(true).setOnlyAlertOnce(true)
                .setWhen(System.currentTimeMillis() - elapsed)
                .setUsesChronometer(!track.paused).setShowWhen(!track.paused)
                .setContentTitle(label + (track.paused ? "已暂停 · " + android.text.format.DateUtils.formatElapsedTime(elapsed / 1000) : "中"))
                .setContentText(metrics);
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return builder.build();
    }

    private boolean visible() {
        return notifications.areNotificationsEnabled() &&
                notifications.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private void publish() {
        if (visible()) notifications.notify(ID, notification());
    }

    private JSObject snapshot(int offset) {
        long now = SystemClock.elapsedRealtime();
        track.checkSignal(now);
        JSObject result = new JSObject();
        result.put("type", type);
        result.put("startedAt", startedAt);
        result.put("online", online);
        result.put("paused", track.paused);
        result.put("elapsedMs", track.elapsed(now));
        result.put("status", track.status);
        result.put("notification", visible());
        if (track.hasMotion) result.put("steps", track.steps);
        if (track.kilometres() > 0) result.put("distanceKm", track.kilometres());
        JSArray points = new JSArray();
        for (int i = Math.max(0, offset); i < track.points.size(); i++) {
            WorkoutTrack.Point p = track.points.get(i);
            JSObject point = new JSObject();
            point.put("lat", p.lat());
            point.put("lng", p.lng());
            point.put("newSegment", p.newSegment());
            points.put(point);
        }
        result.put("offset", offset);
        result.put("points", points);
        return result;
    }

    @Override public void onLocationChanged(Location location) {
        if (!locationEnabled || !location.hasAccuracy()) return;
        track.location(SystemClock.elapsedRealtime(), location.getElapsedRealtimeNanos() / 1_000_000L,
                location.getLatitude(), location.getLongitude(), location.getAccuracy(),
                location.hasSpeed() ? location.getSpeed() : Double.NaN);
    }
    @Override public void onProviderDisabled(String provider) { track.signal("disabled", SystemClock.elapsedRealtime()); }
    @Override public void onProviderEnabled(String provider) { track.signal("waiting", SystemClock.elapsedRealtime()); }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override public void onSensorChanged(SensorEvent event) {
        if (track.paused) return;
        if (event.sensor.getType() == Sensor.TYPE_STEP_DETECTOR) track.step(event.timestamp / 1_000_000L);
        else {
            float[] v = event.values;
            track.motion(event.timestamp / 1_000_000L, Math.sqrt(v[0]*v[0] + v[1]*v[1] + v[2]*v[2]));
        }
    }
    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    @Override public IBinder onBind(Intent intent) { return null; }

    private void shutdown() {
        current = null;
        detach();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    @Override public void onDestroy() {
        if (current == this) current = null;
        detach();
        super.onDestroy();
    }
}
