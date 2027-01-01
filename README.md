# SMS Forwarder

SMS Forwarder is an Android application that lets you forward incoming SMS messages to a Telegram destination configured by the user.

## Features

- Detect incoming SMS messages.
- Forward SMS content to a Telegram chat using the Telegram Bot API.
- Configure the Telegram destination and forwarding settings in the app.
- Enable or disable forwarding according to your needs.
- User-controlled setup and permission requests.

## How to Get Started

1. Install the application on your Android device.
2. Open SMS Forwarder.
3. Grant the Android permissions required for the features you want to use.
4. Configure your Telegram bot and destination chat in the app.
5. Review your forwarding settings and enable forwarding when ready.

## Configure Telegram

SMS Forwarder uses Telegram to deliver forwarded messages.

1. Create a Telegram bot with [@BotFather](https://t.me/BotFather).
2. Follow Telegram's instructions to obtain the bot token.
3. Enter the required bot and destination details in SMS Forwarder.
4. Confirm that the destination chat is correct before enabling forwarding.

**Keep your bot token private.** Anyone with access to the token may be able to control your bot. Do not publish it in source code, screenshots, issue reports, or public repositories.

## Permissions

SMS forwarding requires access to incoming SMS messages and an internet connection. Android may request SMS-related and notification permissions depending on the app's features and your Android version.

Permissions are used to provide the functionality described by the app. Review each Android permission prompt and grant access only if you agree to the requested use.

## Privacy and Security

SMS messages may contain sensitive information, such as verification codes, personal conversations, and financial notifications.

- Forwarding should be enabled only with the device owner's knowledge and consent.
- Messages selected for forwarding are transmitted to Telegram and delivered to the destination configured by the user.
- Check the destination chat carefully before enabling forwarding.
- Do not forward confidential or sensitive messages unless you understand and accept the privacy implications.
- Protect your Telegram bot token and your device.

For more information, review the application's privacy policy.

## Build from Source

### Requirements

- Android Studio
- JDK version required by the project's Gradle configuration
- Android SDK components required by the project

### Clone the Repository

```bash
git clone https://github.com/ali13788731/sms-pay.git
cd sms-pay
```

### Build

On macOS or Linux:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is usually generated under:

```text
app/build/outputs/apk/debug/
```

## Repository

[GitHub Repository](https://github.com/ali13788731/sms-pay)

## Disclaimer

Use this application only on devices and with messages that you are authorized to access. You are responsible for obtaining the necessary consent, protecting forwarded information, and complying with applicable laws and Telegram's terms of service.
