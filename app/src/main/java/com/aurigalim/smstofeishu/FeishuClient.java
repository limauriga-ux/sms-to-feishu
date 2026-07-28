package com.aurigalim.smstofeishu;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class FeishuClient {
    private static final String TOKEN_URL =
            "https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal";
    private static final String MESSAGE_URL =
            "https://open.feishu.cn/open-apis/im/v1/messages";

    private FeishuClient() {
    }

    static Result sendSms(Context context, String sender, String body, long receivedAtMillis) {
        return sendSms(context, new PendingSmsStore.PendingSms(
                "",
                sender,
                body,
                receivedAtMillis,
                DeviceInfo.name(context),
                0,
                0L,
                ""));
    }

    static Result sendSms(Context context, PendingSmsStore.PendingSms sms) {
        String appId = SettingsStore.appId(context);
        String appSecret = SettingsStore.appSecret(context);
        String receiveId = SettingsStore.receiveId(context);
        String receiveIdType = SettingsStore.receiveIdType(context);
        Result validation = validateConfig(appId, appSecret, receiveId);
        if (!validation.ok) {
            return validation;
        }

        String displaySender = SettingsStore.maskSender(context) ? maskSender(sms.sender) : emptyToUnknown(sms.sender);
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(new Date(sms.receivedAtMillis));
        String text = "新短信\n"
                + "设备: " + emptyToUnknownDevice(sms.deviceName) + "\n"
                + "来自: " + displaySender + "\n"
                + "时间: " + time + "\n"
                + "内容:\n" + nullToEmpty(sms.body);

        return sendText(appId, appSecret, receiveIdType, receiveId, text);
    }

    static Result sendTest(Context context) {
        String appId = SettingsStore.appId(context);
        String appSecret = SettingsStore.appSecret(context);
        String receiveId = SettingsStore.receiveId(context);
        String receiveIdType = SettingsStore.receiveIdType(context);
        Result validation = validateConfig(appId, appSecret, receiveId);
        if (!validation.ok) {
            return validation;
        }

        String text = "SMS to Feishu 测试消息\n"
                + "如果你看到了这条私聊消息，应用机器人通道已经连通。";
        return sendText(appId, appSecret, receiveIdType, receiveId, text);
    }

    private static Result validateConfig(String appId, String appSecret, String receiveId) {
        if (appId.isEmpty()) {
            return new Result(false, "请先填写 app_id");
        }
        if (appSecret.isEmpty()) {
            return new Result(false, "请先填写 app_secret");
        }
        if (receiveId.isEmpty()) {
            return new Result(false, "请先填写接收人标识");
        }
        return new Result(true, "OK");
    }

    private static Result sendText(String appId, String appSecret, String receiveIdType,
                                   String receiveId, String text) {
        Result token = fetchTenantAccessToken(appId, appSecret);
        if (!token.ok) {
            return token;
        }
        return postMessage(token.message, receiveIdType, receiveId, text);
    }

    private static Result fetchTenantAccessToken(String appId, String appSecret) {
        try {
            JSONObject payload = new JSONObject()
                    .put("app_id", appId)
                    .put("app_secret", appSecret);
            HttpResponse response = postJson(TOKEN_URL, null, payload);
            JSONObject json = new JSONObject(response.body);
            int code = json.optInt("code", -1);
            if (response.statusCode < 200 || response.statusCode >= 300 || code != 0) {
                return new Result(false, "获取 tenant_access_token 失败: HTTP "
                        + response.statusCode + " " + response.body);
            }
            String token = json.optString("tenant_access_token", "");
            if (token.isEmpty()) {
                return new Result(false, "获取 tenant_access_token 失败: 响应里没有 token");
            }
            return new Result(true, token);
        } catch (Exception error) {
            return new Result(false, "获取 tenant_access_token 失败: "
                    + error.getClass().getSimpleName() + ": " + error.getMessage());
        }
    }

    private static Result postMessage(String tenantAccessToken, String receiveIdType,
                                      String receiveId, String text) {
        try {
            JSONObject content = new JSONObject().put("text", text);
            JSONObject payload = new JSONObject()
                    .put("receive_id", receiveId)
                    .put("msg_type", "text")
                    .put("content", content.toString());
            HttpResponse response = postJson(MESSAGE_URL + "?receive_id_type=" + receiveIdType,
                    tenantAccessToken, payload);
            JSONObject json = new JSONObject(response.body);
            int code = json.optInt("code", -1);
            boolean ok = response.statusCode >= 200 && response.statusCode < 300 && code == 0;
            return new Result(ok, "HTTP " + response.statusCode + ": " + response.body);
        } catch (Exception error) {
            return new Result(false, "发送消息失败: "
                    + error.getClass().getSimpleName() + ": " + error.getMessage());
        }
    }

    private static HttpResponse postJson(String urlString, String bearerToken, JSONObject payload) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (bearerToken != null && !bearerToken.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }

            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }

            int code = connection.getResponseCode();
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream(),
                    StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return new HttpResponse(code, response.toString());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String maskSender(String sender) {
        String value = emptyToUnknown(sender);
        if (value.length() <= 4) {
            return value;
        }
        return "****" + value.substring(value.length() - 4);
    }

    private static String emptyToUnknown(String value) {
        return value == null || value.trim().isEmpty() ? "未知号码" : value.trim();
    }

    private static String emptyToUnknownDevice(String value) {
        return value == null || value.trim().isEmpty() ? "未知设备" : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static final class HttpResponse {
        final int statusCode;
        final String body;

        HttpResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    static final class Result {
        final boolean ok;
        final String message;

        Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }
}
