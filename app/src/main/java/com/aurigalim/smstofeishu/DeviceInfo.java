package com.aurigalim.smstofeishu;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;

final class DeviceInfo {
    private DeviceInfo() {
    }

    static String name(Context context) {
        String deviceName = Settings.Global.getString(context.getContentResolver(), "device_name");
        if (deviceName != null && !deviceName.trim().isEmpty()) {
            return deviceName.trim();
        }
        String manufacturer = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (model.toLowerCase().startsWith(manufacturer.toLowerCase())) {
            return model;
        }
        return (manufacturer + " " + model).trim();
    }
}
