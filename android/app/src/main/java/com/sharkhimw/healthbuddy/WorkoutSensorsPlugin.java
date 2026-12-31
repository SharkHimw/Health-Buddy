package com.sharkhimw.healthbuddy;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.WindowManager;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

@CapacitorPlugin(name = "WorkoutSensors", permissions = {
    @Permission(alias = "location", strings = {
        Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION
    }),
    @Permission(alias = "camera", strings = { Manifest.permission.CAMERA })
})
public class WorkoutSensorsPlugin extends Plugin implements SensorEventListener, LocationListener {
    private SensorManager sensors;
    private LocationManager locations;
    private boolean motionRequested;
    private boolean workoutRequested;
    private boolean locationEnabled;
    private boolean foreground = true;

    @Override
    public void load() {
        sensors = getContext().getSystemService(SensorManager.class);
        locations = getContext().getSystemService(LocationManager.class);
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            Uri app = Uri.fromParts("package", getContext().getPackageName(), null);
            try {
                getActivity().startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app));
                call.resolve();
            } catch (ActivityNotFoundException | SecurityException e) {
                call.reject("请从手机设置进入健康伙伴的应用权限。");
            }
        });
    }

    @PluginMethod
    public void setMotion(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            motionRequested = call.getBoolean("enabled", false);
            updateMotion();
            call.resolve();
        });
    }

    private void updateMotion() {
        if (sensors == null) return;
        sensors.unregisterListener(this);
        if (!foreground || !motionRequested) return;
        Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer != null) sensors.registerListener(this, accelerometer, 40000);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!foreground || !motionRequested) return;
        float[] v = event.values;
        JSObject data = new JSObject();
        data.put("magnitude", Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
        data.put("time", event.timestamp / 1_000_000L);
        notifyListeners("motion", data);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @PluginMethod
    public void setWorkout(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            workoutRequested = call.getBoolean("enabled", false);
            locationEnabled = workoutRequested && call.getBoolean("locationEnabled", true);
            updateWorkout();
            call.resolve();
        });
    }

    private void updateWorkout() {
        if (locations != null) locations.removeUpdates(this);
        if (!foreground || !workoutRequested) {
            getActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            return;
        }
        getActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!locationEnabled) return;
        if (getContext().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            status("denied");
            return;
        }
        if (locations == null || !locations.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
            status("unavailable");
            return;
        }
        try {
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper());
            status(locations.isProviderEnabled(LocationManager.GPS_PROVIDER) ? "waiting" : "disabled");
        } catch (SecurityException e) {
            status("denied");
        } catch (IllegalArgumentException e) {
            status("unavailable");
        }
    }

    private void status(String value) {
        JSObject data = new JSObject();
        data.put("status", value);
        notifyListeners("position", data);
    }

    @Override
    public void onLocationChanged(Location location) {
        if (!foreground || !workoutRequested || !locationEnabled || !location.hasAccuracy()) return;
        JSObject data = new JSObject();
        data.put("latitude", location.getLatitude());
        data.put("longitude", location.getLongitude());
        data.put("accuracy", location.getAccuracy());
        data.put("timestamp", location.getTime());
        if (location.hasSpeed()) data.put("speed", location.getSpeed());
        notifyListeners("position", data);
    }

    @Override
    public void onProviderDisabled(String provider) { status("disabled"); }

    @Override
    public void onProviderEnabled(String provider) { status("waiting"); }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    protected void handleOnResume() {
        foreground = true;
        if (motionRequested) updateMotion();
        if (workoutRequested) updateWorkout();
    }

    @Override
    protected void handleOnPause() {
        foreground = false;
        updateMotion();
        updateWorkout();
    }

    @Override
    protected void handleOnStop() {
        // 部分 WebView 切到后台时不会立即发出 visibilitychange。
        if (workoutRequested) {
            workoutRequested = false;
            status("interrupted");
        }
    }

    @Override
    protected void handleOnDestroy() {
        motionRequested = false;
        workoutRequested = false;
        updateMotion();
        updateWorkout();
    }
}
