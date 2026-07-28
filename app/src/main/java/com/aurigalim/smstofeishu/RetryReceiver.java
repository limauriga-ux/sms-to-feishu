package com.aurigalim.smstofeishu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class RetryReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (PendingSmsStore.ACTION_RETRY.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            PendingSmsStore.flushAsync(context);
        }
    }
}
