package com.sharkhimw.healthbuddy;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.provider.Settings;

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
    @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS }),
    @Permission(alias = "activity", strings = { Manifest.permission.ACTIVITY_RECOGNITION }),
    @Permission(alias = "camera", strings = { Manifest.permission.CAMERA })
})
public class WorkoutSensorsPlugin extends Plugin implements SensorEventListener {
    private SensorManager sensors;
    private boolean motionRequested;
    private boolean foreground = true;

    @Override
    public void load() {
        sensors = getContext().getSystemService(SensorManager.class);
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
    public void workout(PluginCall call) {
        getActivity().runOnUiThread(() -> WorkoutService.command(getContext().getApplicationContext(), call));
    }

    @PluginMethod
    public void platform(PluginCall call) {
        call.resolve(new JSObject().put("sdk", android.os.Build.VERSION.SDK_INT));
    }

    // 日常计步仅在前台运行，独立的运动服务不受 Activity 暂停影响。
    @Override protected void handleOnResume() {
        foreground = true;
        updateMotion();
    }

    @Override protected void handleOnPause() {
        foreground = false;
        updateMotion();
    }

    @Override protected void handleOnDestroy() {
        motionRequested = false;
        updateMotion();
    }
}
