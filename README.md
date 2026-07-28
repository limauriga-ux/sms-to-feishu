# SMS to Feishu

Small Android app that forwards incoming SMS messages to a Feishu/Lark app bot private chat.

## Features

- Receives SMS via `android.provider.Telephony.SMS_RECEIVED`.
- Sends messages through Feishu Open Platform app bot APIs.
- Supports `email`, `open_id`, `user_id`, and `union_id` recipient IDs.
- Masks sender numbers by default, showing only the last four characters.
- Adds the local device name to forwarded messages.
- Stores pending SMS messages locally before sending.
- Retries failed sends with backoff: 1, 2, 5, 15, then 60 minutes.
- Flushes the pending queue on app open, next SMS, retry alarm, and boot.

## Build

This project intentionally avoids Gradle/Android plugin dependencies. It builds with the local Android SDK command-line tools.

```bash
./build-apk.sh
```

The signed debug APK is written to:

```text
build/sms-to-feishu.apk
```

## Install

```bash
adb install -r build/sms-to-feishu.apk
```

Open the app and configure:

- Feishu `app_id`
- Feishu `app_secret`
- recipient ID type
- recipient ID

Then grant SMS permission and use the test button to verify the bot message path.

## Notes

The app stores `app_secret` in Android app-private storage for convenience. For stronger security, put the Feishu credentials behind a small server-side relay and have the phone call that relay instead.
