package com.aurigalim.smstofeishu;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int REQUEST_SMS = 1001;

    private EditText appIdInput;
    private EditText appSecretInput;
    private EditText receiveIdInput;
    private Spinner receiveIdTypeInput;
    private CheckBox maskSenderInput;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        loadSettings();
        updatePermissionStatus();
        PendingSmsStore.flushAsync(this);
    }

    private void buildUi() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        scrollView.addView(root);

        TextView title = new TextView(this);
        title.setText("SMS to Feishu");
        title.setTextSize(24);
        title.setTextColor(Color.rgb(24, 31, 43));
        title.setGravity(Gravity.START);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("收到短信后通过飞书应用机器人私聊推送。");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.rgb(94, 103, 120));
        subtitle.setPadding(0, dp(6), 0, dp(18));
        root.addView(subtitle, matchWrap());

        root.addView(label("飞书 app_id"));
        appIdInput = new EditText(this);
        appIdInput.setSingleLine(true);
        appIdInput.setInputType(InputType.TYPE_CLASS_TEXT);
        appIdInput.setHint("cli_xxx");
        root.addView(appIdInput, matchWrap());

        root.addView(label("飞书 app_secret"));
        appSecretInput = new EditText(this);
        appSecretInput.setSingleLine(true);
        appSecretInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        appSecretInput.setHint("应用凭证里的 App Secret");
        root.addView(appSecretInput, matchWrap());

        root.addView(label("接收人类型"));
        receiveIdTypeInput = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{"email", "open_id", "user_id", "union_id"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        receiveIdTypeInput.setAdapter(adapter);
        root.addView(receiveIdTypeInput, matchWrap());

        root.addView(label("接收人标识"));
        receiveIdInput = new EditText(this);
        receiveIdInput.setSingleLine(true);
        receiveIdInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        receiveIdInput.setHint("你的飞书登录邮箱，或 ou_xxx");
        root.addView(receiveIdInput, matchWrap());

        TextView warning = new TextView(this);
        warning.setText("提示：app_secret 会保存在本机应用私有存储。更安全的做法是用一个中转服务保存密钥。");
        warning.setTextSize(12);
        warning.setTextColor(Color.rgb(126, 83, 32));
        warning.setPadding(0, dp(8), 0, dp(4));
        root.addView(warning, matchWrap());

        maskSenderInput = new CheckBox(this);
        maskSenderInput.setText("推送时隐藏号码前缀，只显示末四位");
        maskSenderInput.setTextSize(14);
        maskSenderInput.setPadding(0, dp(8), 0, dp(8));
        root.addView(maskSenderInput, matchWrap());

        Button save = button("保存配置");
        save.setOnClickListener(v -> {
            saveSettings();
            updateStatus("配置已保存");
        });
        root.addView(save, matchWrapWithTop(12));

        Button permission = button("申请短信权限");
        permission.setOnClickListener(v -> requestSmsPermission());
        root.addView(permission, matchWrapWithTop(8));

        Button test = button("发送测试消息");
        test.setOnClickListener(v -> {
            saveSettings();
            updateStatus("正在发送测试消息...");
            new Thread(() -> {
                FeishuClient.Result result = FeishuClient.sendTest(getApplicationContext());
                runOnUiThread(() -> updateStatus((result.ok ? "测试成功: " : "测试失败: ") + result.message));
            }, "feishu-test").start();
        });
        root.addView(test, matchWrapWithTop(8));

        statusText = new TextView(this);
        statusText.setTextSize(13);
        statusText.setTextColor(Color.rgb(67, 77, 94));
        statusText.setPadding(0, dp(18), 0, 0);
        root.addView(statusText, matchWrap());

        setContentView(scrollView);
    }

    private void loadSettings() {
        SharedPreferences prefs = SettingsStore.prefs(this);
        appIdInput.setText(prefs.getString(SettingsStore.KEY_APP_ID, ""));
        appSecretInput.setText(prefs.getString(SettingsStore.KEY_APP_SECRET, ""));
        receiveIdInput.setText(SettingsStore.receiveId(this));
        selectReceiveIdType(prefs.getString(SettingsStore.KEY_RECEIVE_ID_TYPE, "email"));
        maskSenderInput.setChecked(prefs.getBoolean(SettingsStore.KEY_MASK_SENDER, true));
        applyLaunchExtras();
    }

    private void saveSettings() {
        SettingsStore.prefs(this)
                .edit()
                .putString(SettingsStore.KEY_APP_ID, appIdInput.getText().toString().trim())
                .putString(SettingsStore.KEY_APP_SECRET, appSecretInput.getText().toString().trim())
                .putString(SettingsStore.KEY_RECEIVE_ID_TYPE, receiveIdTypeInput.getSelectedItem().toString())
                .putString(SettingsStore.KEY_RECEIVE_ID, receiveIdInput.getText().toString().trim())
                .putBoolean(SettingsStore.KEY_MASK_SENDER, maskSenderInput.isChecked())
                .apply();
    }

    private void applyLaunchExtras() {
        Bundle extras = getIntent().getExtras();
        if (extras == null) {
            return;
        }
        boolean changed = false;
        if (extras.containsKey(SettingsStore.KEY_APP_ID)) {
            appIdInput.setText(extras.getString(SettingsStore.KEY_APP_ID, ""));
            changed = true;
        }
        if (extras.containsKey(SettingsStore.KEY_APP_SECRET)) {
            appSecretInput.setText(extras.getString(SettingsStore.KEY_APP_SECRET, ""));
            changed = true;
        }
        if (extras.containsKey(SettingsStore.KEY_RECEIVE_ID_TYPE)) {
            selectReceiveIdType(extras.getString(SettingsStore.KEY_RECEIVE_ID_TYPE, "email"));
            changed = true;
        }
        if (extras.containsKey(SettingsStore.KEY_RECEIVE_ID)) {
            receiveIdInput.setText(extras.getString(SettingsStore.KEY_RECEIVE_ID, ""));
            changed = true;
        }
        if (changed) {
            saveSettings();
        }
    }

    private void selectReceiveIdType(String value) {
        for (int i = 0; i < receiveIdTypeInput.getCount(); i++) {
            if (receiveIdTypeInput.getItemAtPosition(i).toString().equals(value)) {
                receiveIdTypeInput.setSelection(i);
                return;
            }
        }
        receiveIdTypeInput.setSelection(0);
    }

    private void requestSmsPermission() {
        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED) {
            updatePermissionStatus();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, REQUEST_SMS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_SMS) {
            updatePermissionStatus();
        }
    }

    private void updatePermissionStatus() {
        boolean granted = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        updateStatus(granted ? "短信权限已授权，等待新短信。" : "请先授权短信权限。");
    }

    private void updateStatus(String text) {
        statusText.setText(text);
    }

    private TextView label(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(13);
        label.setTextColor(Color.rgb(43, 50, 64));
        label.setPadding(0, dp(12), 0, dp(4));
        return label;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        return button;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams matchWrapWithTop(int top) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(top);
        return params;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
