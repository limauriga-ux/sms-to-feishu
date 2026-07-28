package com.aurigalim.smstofeishu;

import android.content.Context;
import android.content.SharedPreferences;

final class SettingsStore {
    static final String PREFS = "sms_to_feishu";
    static final String KEY_APP_ID = "app_id";
    static final String KEY_APP_SECRET = "app_secret";
    static final String KEY_RECEIVE_ID = "receive_id";
    static final String KEY_RECEIVE_ID_TYPE = "receive_id_type";
    static final String KEY_MASK_SENDER = "mask_sender";

    private SettingsStore() {
    }

    static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String appId(Context context) {
        return prefs(context).getString(KEY_APP_ID, "").trim();
    }

    static String appSecret(Context context) {
        return prefs(context).getString(KEY_APP_SECRET, "").trim();
    }

    static String receiveId(Context context) {
        String value = prefs(context).getString(KEY_RECEIVE_ID, "").trim();
        if (value.isEmpty()) {
            value = prefs(context).getString("open_id", "").trim();
        }
        return value;
    }

    static String receiveIdType(Context context) {
        return prefs(context).getString(KEY_RECEIVE_ID_TYPE, "email").trim();
    }

    static boolean maskSender(Context context) {
        return prefs(context).getBoolean(KEY_MASK_SENDER, true);
    }
}
