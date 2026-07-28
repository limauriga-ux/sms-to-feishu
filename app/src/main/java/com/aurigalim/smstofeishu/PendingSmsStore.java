package com.aurigalim.smstofeishu;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class PendingSmsStore {
    static final String ACTION_RETRY = "com.aurigalim.smstofeishu.RETRY_PENDING";

    private static final String TAG = "SmsToFeishu";
    private static final String KEY_QUEUE = "pending_sms_queue";
    private static final Object LOCK = new Object();
    private static final int MAX_PENDING = 200;
    private static final int MAX_SENDS_PER_FLUSH = 10;

    private PendingSmsStore() {
    }

    static void enqueue(Context context, String sender, String body, long receivedAtMillis) {
        synchronized (LOCK) {
            List<PendingSms> queue = load(context);
            if (queue.size() >= MAX_PENDING) {
                queue.remove(0);
            }
            queue.add(new PendingSms(
                    UUID.randomUUID().toString(),
                    sender,
                    body,
                    receivedAtMillis,
                    DeviceInfo.name(context),
                    0,
                    0L,
                    ""));
            save(context, queue);
            scheduleRetryIfNeeded(context, queue);
        }
    }

    static void flushAsync(Context context) {
        Context appContext = context.getApplicationContext();
        new Thread(() -> flush(appContext), "sms-feishu-queue-flush").start();
    }

    static void flush(Context context) {
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            List<PendingSms> queue = load(context);
            if (queue.isEmpty()) {
                cancelRetry(context);
                return;
            }

            List<PendingSms> kept = new ArrayList<>();
            int sentAttempts = 0;
            for (PendingSms sms : queue) {
                if (sms.nextAttemptAtMillis > now || sentAttempts >= MAX_SENDS_PER_FLUSH) {
                    kept.add(sms);
                    continue;
                }

                sentAttempts++;
                FeishuClient.Result result = FeishuClient.sendSms(context, sms);
                Log.i(TAG, "Forward result: " + result.ok + " " + result.message);
                if (!result.ok) {
                    sms.attempts++;
                    sms.lastError = result.message;
                    sms.nextAttemptAtMillis = now + retryDelayMillis(sms.attempts);
                    kept.add(sms);
                }
            }

            save(context, kept);
            scheduleRetryIfNeeded(context, kept);
        }
    }

    private static long retryDelayMillis(int attempts) {
        switch (Math.min(attempts, 5)) {
            case 1:
                return 60_000L;
            case 2:
                return 120_000L;
            case 3:
                return 300_000L;
            case 4:
                return 900_000L;
            default:
                return 3_600_000L;
        }
    }

    private static void scheduleRetryIfNeeded(Context context, List<PendingSms> queue) {
        if (queue.isEmpty()) {
            cancelRetry(context);
            return;
        }

        long next = Long.MAX_VALUE;
        for (PendingSms sms : queue) {
            if (sms.nextAttemptAtMillis <= 0L) {
                next = System.currentTimeMillis() + 5_000L;
                break;
            }
            next = Math.min(next, sms.nextAttemptAtMillis);
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        PendingIntent intent = retryIntent(context);
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, intent);
            Log.i(TAG, "Scheduled retry at " + next + " for " + queue.size() + " pending SMS");
        } catch (SecurityException error) {
            Log.w(TAG, "Retry alarm was blocked; pending queue will retry on next app/SMS event", error);
        }
    }

    private static void cancelRetry(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(retryIntent(context));
        }
    }

    private static PendingIntent retryIntent(Context context) {
        Intent intent = new Intent(context, RetryReceiver.class).setAction(ACTION_RETRY);
        return PendingIntent.getBroadcast(
                context,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static List<PendingSms> load(Context context) {
        SharedPreferences prefs = SettingsStore.prefs(context);
        String raw = prefs.getString(KEY_QUEUE, "[]");
        List<PendingSms> queue = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                queue.add(new PendingSms(
                        item.optString("id"),
                        item.optString("sender"),
                        item.optString("body"),
                        item.optLong("receivedAtMillis"),
                        item.optString("deviceName"),
                        item.optInt("attempts"),
                        item.optLong("nextAttemptAtMillis"),
                        item.optString("lastError")));
            }
        } catch (Exception error) {
            Log.w(TAG, "Failed to load pending queue; starting empty", error);
        }
        return queue;
    }

    private static void save(Context context, List<PendingSms> queue) {
        JSONArray array = new JSONArray();
        try {
            for (PendingSms sms : queue) {
                array.put(new JSONObject()
                        .put("id", sms.id)
                        .put("sender", sms.sender)
                        .put("body", sms.body)
                        .put("receivedAtMillis", sms.receivedAtMillis)
                        .put("deviceName", sms.deviceName)
                        .put("attempts", sms.attempts)
                        .put("nextAttemptAtMillis", sms.nextAttemptAtMillis)
                        .put("lastError", sms.lastError));
            }
        } catch (Exception error) {
            Log.w(TAG, "Failed to save pending queue", error);
        }
        SettingsStore.prefs(context).edit().putString(KEY_QUEUE, array.toString()).apply();
    }

    static final class PendingSms {
        final String id;
        final String sender;
        final String body;
        final long receivedAtMillis;
        final String deviceName;
        int attempts;
        long nextAttemptAtMillis;
        String lastError;

        PendingSms(String id, String sender, String body, long receivedAtMillis, String deviceName,
                   int attempts, long nextAttemptAtMillis, String lastError) {
            this.id = id;
            this.sender = sender;
            this.body = body;
            this.receivedAtMillis = receivedAtMillis;
            this.deviceName = deviceName;
            this.attempts = attempts;
            this.nextAttemptAtMillis = nextAttemptAtMillis;
            this.lastError = lastError;
        }
    }
}
