package com.sharkhimw.healthbuddy;

import android.content.Context;
import android.content.SharedPreferences;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** 调试版仅记录体验账号编号，不保存登录凭证。 */
@CapacitorPlugin(name = "DemoSession")
public class DemoSessionPlugin extends Plugin {
    private SharedPreferences preferences() {
        return getContext().getSharedPreferences("demo_session", Context.MODE_PRIVATE);
    }

    @PluginMethod
    public void read(PluginCall call) {
        JSObject result = new JSObject();
        result.put("id", preferences().getString("id", ""));
        call.resolve(result);
    }

    @PluginMethod
    public void save(PluginCall call) {
        String id = call.getString("id", "");
        SharedPreferences.Editor edit = preferences().edit();
        if (id.isEmpty()) edit.remove("id");
        else edit.putString("id", id);
        // 在 Capacitor 插件线程等待落盘，避免用户退出后立即终止进程时恢复旧值。
        if (edit.commit()) call.resolve();
        else call.reject("无法保存体验账号选择");
    }
}
