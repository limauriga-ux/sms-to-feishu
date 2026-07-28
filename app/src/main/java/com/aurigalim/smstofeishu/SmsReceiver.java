package com.aurigalim.smstofeishu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
public final class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }

        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0) {
            return;
        }

        String sender = messages[0].getDisplayOriginatingAddress();
        StringBuilder body = new StringBuilder();
        long receivedAt = System.currentTimeMillis();
        for (SmsMessage message : messages) {
            if (message == null) {
                continue;
            }
            body.append(message.getDisplayMessageBody());
            if (message.getTimestampMillis() > 0) {
                receivedAt = message.getTimestampMillis();
            }
        }

        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();
        final String finalSender = sender;
        final String finalBody = body.toString();
        final long finalReceivedAt = receivedAt;
        new Thread(() -> {
            try {
                PendingSmsStore.enqueue(appContext, finalSender, finalBody, finalReceivedAt);
                PendingSmsStore.flushAsync(appContext);
            } finally {
                pendingResult.finish();
            }
        }, "sms-feishu-forward").start();
    }
}
