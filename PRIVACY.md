# Privacy Policy — SMS Forwarder

**Last updated:** January 1, 2027  
**Application:** SMS Forwarder  
**Package name:** `ir.smsforward`

This policy explains how SMS Forwarder accesses, processes, stores, and shares information when you use the application. Please read it before enabling SMS forwarding or connecting an external service.

## 1. What the App Does

SMS Forwarder lets you create rules that process incoming SMS messages and forward matching messages to destinations you choose. Destinations can include phone numbers and user-configured internet channels.

A message is forwarded only when it matches an enabled rule and the corresponding forwarding feature is configured. You are responsible for checking your rules and destinations.

## 2. Permissions and Why They Are Needed

The app requests the following Android permissions for its features:

- **Receive SMS (`RECEIVE_SMS`):** Detect incoming SMS messages so enabled rules can be applied.
- **Read SMS (`READ_SMS`):** Optional. Read sender addresses and dates from the SMS inbox to help you select or filter senders. The sender-picker feature does not need to read or store the message bodies.
- **Send SMS (`SEND_SMS`):** Send a matching message to a phone-number destination when you configure that action. Your mobile operator may charge for these messages.
- **Read phone state (`READ_PHONE_STATE`):** Identify the SIM slot associated with a received message and support SIM-related rule settings.
- **Internet (`INTERNET`):** Connect to the external channel or service that you configure, and perform app update or subscription checks where configured.
- **Notifications (`POST_NOTIFICATIONS`):** Show app notifications, such as subscription reminders and update notices. This permission is relevant on Android versions that require it.
- **Receive boot completed (`RECEIVE_BOOT_COMPLETED`):** Resume scheduled update, subscription, and background tasks after the device restarts.
- **Bazaar billing (`com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR`):** Communicate with Cafe Bazaar for in-app subscription purchases and subscription status.

The app does **not** request the Android `READ_CONTACTS` permission. When you choose a contact, Android's system contact picker is used; the app does not obtain general access to your address book.

You can manage or revoke permissions in Android Settings. Revoking a permission may disable the related feature.

## 3. Information Processed

Depending on the features and rules you enable, the app may process:

- The sender address or phone number of an incoming SMS.
- The text of an incoming SMS, in order to evaluate your rules and prepare a message for a destination.
- The received SIM slot and message time.
- Optional extracted information, such as a one-time password (OTP), transaction amount, or balance, if you enable the relevant advanced features.
- Channel configuration information that you enter, such as bot tokens, chat IDs, server addresses, SMTP settings, and optional webhook credentials.
- Subscription information returned by Cafe Bazaar, such as subscription status, plan, purchase date, and order identifier.

The app does not need to upload your entire SMS inbox to operate. SMS content is processed on your device and is sent to an external destination only when an enabled rule instructs the app to forward it.

## 4. Where Information Is Stored

The app stores settings and operational data locally on your device. This may include:

- Your forwarding rules and app preferences.
- Channel configuration and credentials. Channel secrets are protected using Android Keystore-backed encryption where supported.
- Sending history: sender, time and status, plus the received and forwarded message text, encrypted with Android Keystore, so that details can be shown. Kept for 60 days by default; you can change this (including forever) in Settings, or clear the log in the app.
- Sender suggestions, such as sender addresses, counts, and dates, rather than message bodies.
- Optional finance records, if you enable the finance feature. These may include sender, date, transaction type, amount, balance, and category.
- Pending messages awaiting a retry. A pending message may remain on the device for up to 24 hours and is encrypted using Android Keystore-backed encryption. If secure encryption is unavailable, the app does not retain the message in that retry queue.
- Delivery status history: sender, destination (number or channel name), rule name, status, error reason and time, plus the message text, encrypted with Android Keystore. Kept for 60 days by default; you can change this (including forever) in Settings, and clear finished entries in the app. It never leaves the device.
- A backup SMS waiting for the online result: its text and destination numbers, encrypted, until it is sent or no longer needed.
- The app reads the network state (ACCESS_NETWORK_STATE) only to know whether the phone is online.
- Subscription details needed to display your subscription status and history.

The Android application manifest disables Android app backup (`allowBackup=false`). The app does not operate a cloud account or its own server for storing your SMS messages.

## 5. Sharing and External Services

**SMS Forwarder does not send your SMS messages to a developer-operated server.** If you configure a forwarding channel, matching message content is sent directly from your device to the service or destination you selected.

Supported channel types include:

- **Telegram:** `api.telegram.org`, or a server address you configure.
- **Bale:** `tapi.bale.ai`, or a server address you configure.
- **Rubika:** `botapi.rubika.ir`, or a server address you configure.
- **Eitaa:** `eitaayar.ir`, or a server address you configure.
- **ntfy:** `ntfy.sh`, or a server address you configure.
- **Webhook:** The HTTPS endpoint that you enter.
- **Email (SMTP):** The mail server and recipient addresses that you enter.

The receiving service will process information under its own privacy policy and terms. Once a message has been delivered to that service, its handling, retention, and onward disclosure are controlled by that service, not by SMS Forwarder.

For webhooks, the app can include sender, message text, SIM, time, rule name, and optional extracted fields in the request. If you configure webhook encryption, the sensitive payload is encrypted before transmission. Review the endpoint and its security before enabling it.

Only configure destinations that you trust. Do not forward verification codes, financial messages, or other sensitive information unless you understand and accept the risks.

## 6. Updates, Diagnostics, and Analytics

When an update-check URL is configured in the app, SMS Forwarder may retrieve a small update-information file to check whether a newer version is available. This check is separate from SMS forwarding and is not intended to transmit SMS content.

The app does not include third-party advertising, analytics, or crash-reporting SDKs according to the current project implementation.

## 7. Subscriptions and Payments

Optional premium features are purchased through the Cafe Bazaar application and its billing service. Payment processing is handled by Cafe Bazaar. SMS Forwarder does not collect or store your bank card number or banking credentials.

The app checks subscription status through Cafe Bazaar on the same device and stores the subscription details needed to show your plan and purchase history. Please also review Cafe Bazaar's own privacy policy and terms.

## 8. Backups You Create

The app provides an option to export rules, channels, and settings to a backup file. You choose where to save or share that file. Depending on the export options you select, the backup may include channel credentials.

You can protect a backup with a password. Keep the backup and its password secure, and do not share them with anyone you do not trust. Anyone who obtains an unencrypted backup, or an encrypted backup together with its password, may be able to access the information it contains.

## 9. Data Retention and Deletion

Information stored by the app remains on your device until you delete it, clear the app's data, or uninstall the app, subject to Android's storage behavior.

To remove locally stored app data, use Android Settings → Apps → SMS Forwarder → Storage → Clear storage/data, or uninstall the app.

Deleting the app does not delete messages that have already been delivered to Telegram, Bale, Rubika, Eitaa, ntfy, an email provider, or a webhook destination. You must contact the relevant service or destination administrator to request deletion of information held there.

## 10. Children's Privacy

SMS Forwarder is a utility for managing SMS forwarding and is not designed specifically for children. A parent or guardian should supervise use by a minor where required by applicable law.

## 11. Your Responsibilities

You must use SMS Forwarder only on a device and with messages you are authorized to access. Obtain any consent required by applicable law before forwarding another person's messages. You are responsible for choosing secure destinations, protecting bot tokens and passwords, and complying with the terms of external services.

## 12. Changes to This Policy

This policy may be updated when app features, permissions, or legal requirements change. The latest version will be published in this repository. The date at the top indicates when this document was last updated.

## 13. Contact

For privacy questions, support, or data-related requests, contact the developer:

- **Email:** [ali_faraji78@yahoo.com](mailto:ali_faraji78@yahoo.com)
- **Phone:** [+98 910 194 5752](tel:+989101945752)

---

This document describes the current project implementation and is not a guarantee that every external service will handle information in the same way. Review the settings and destination details in the app before enabling forwarding.
