# SMS to Feishu

[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](https://github.com/the-shop/mitnc/blob/main/LICENSE)

一个轻量 Android 短信转发工具：手机收到短信后，通过飞书开放平台应用机器人，把短信内容转发到指定飞书私聊。

## 功能

- 监听系统短信广播 `android.provider.Telephony.SMS_RECEIVED`。
- 通过飞书 / Lark 开放平台应用机器人 API 发送私聊消息。
- 支持 `email`、`open_id`、`user_id`、`union_id` 四种接收人标识类型。
- 默认隐藏发件号码前缀，只显示末四位。
- 转发消息里包含本机设备名，方便区分多台手机。
- 短信到达后先写入本地待发送队列，再尝试发送。
- 发送失败时自动退避重试：1、2、5、15、60 分钟。
- 打开 App、收到下一条短信、重试闹钟、手机重启后都会继续冲刷待发送队列。

## 构建

项目刻意不依赖 Gradle 或 Android Gradle Plugin，只使用本机 Android SDK 命令行工具构建。

```bash
./build-apk.sh
```

构建完成后，APK 会输出到：

```text
build/sms-to-feishu.apk
```

## 安装

```bash
adb install -r build/sms-to-feishu.apk
```

安装后打开 App，填写以下配置：

- 飞书应用 `app_id`
- 飞书应用 `app_secret`
- 接收人类型，例如 `open_id` 或 `email`
- 接收人标识

然后授予短信权限，并点击“发送测试消息”验证飞书机器人私聊链路。

## 飞书配置

你需要先在飞书开放平台创建一个应用，并开启机器人能力。应用需要能获取 `tenant_access_token`，并具备发送消息所需权限。

如果要发给个人号，推荐使用该应用下的 `open_id` 作为接收人标识。注意：飞书的 `open_id` 与应用绑定，不同应用下同一个人的 `open_id` 可能不同。

### 接收人类型说明

`email` 不是指通过 SMTP 发送邮件，也不需要配置 SMTP 服务器、邮箱密码或邮件服务商地址。

这里的 `email` 是飞书开放平台发送消息接口里的 `receive_id_type=email`，含义是“用飞书用户邮箱作为接收人标识”。消息仍然会通过飞书应用机器人发送到飞书私聊，而不是发送到邮箱收件箱。

如果 `email` 无法识别目标用户，或者应用可见范围不包含目标账号，请改用该应用下的 `open_id`。

## 多设备使用

多台 Android 手机可以安装同一个 APK，配置同一个飞书接收人。每台手机独立监听本机短信、独立维护本地队列、独立发送飞书消息，因此不会因为同时收到短信而互相冲突。

转发消息会带上 `设备:` 字段，用来区分短信来自哪台手机。

## 安全说明

为了使用方便，当前版本会把 `app_secret` 保存在 Android 应用私有存储中。日常个人使用通常足够，但如果要进一步提高安全性，建议增加一个服务端中转层：手机只请求你的中转服务，由中转服务保存飞书密钥并调用飞书 API。

请不要把真实的 `app_secret`、个人 `open_id`、授权链接或构建产物提交到公开仓库。

## License

本项目使用 [MIT + NO CLAUDE License (MITNC-1.0)](https://github.com/the-shop/mitnc)，见 [LICENSE](LICENSE)。
该协议采用 MIT 式宽松条款，但明确排除 Anthropic, PBC 及其关联方（详见 `LICENSE` Section 2）。
