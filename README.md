# Snikket Android Client

A modernized **Jetpack Compose** Android client for [Snikket](https://snikket.org/) and XMPP servers, focused on simplicity, speed, and automatic end-to-end encryption.

Based on [Conversations](https://conversations.im/) by Daniel Gultsch and the upstream [Snikket Android](https://github.com/snikket-im/snikket-android) client.

---

## Highlights

- **Modern Jetpack Compose UI**: Telegram-inspired Material 3 interface with light, dark, and dynamic color themes, edge-to-edge layouts, and smooth Navigation 3 transitions.
- **Effortless Self-Hosted Onboarding**: No hardcoded server domain and no XMPP/JID jargon. Enter your server address, paste an invite link, or scan an invite QR code to get started.
- **Automatic Server & Inviter Sharing**: Sharing an invite link, QR code, or contact QR automatically carries your logged-in server (and inviter contact) so friends are configured in one tap.
- **Silent End-to-End Encryption**: OMEMO encryption is enabled and managed automatically behind the scenes—no manual key setup for everyday users—with an optional collapsed **Advanced** section in Settings.
- **Modernized Across Every Screen**:
  - Onboarding (Welcome, Server Picker, Create Account / Sign In)
  - Chats list & live chat conversation (grouped bubbles, swipe-to-reply, reactions, voice messages, media viewer, global search)
  - Telegram-style dark voice & video call overlay (retaining native WebRTC video rendering and Picture-in-Picture)
  - Invite a Friend (high-contrast QR card, copyable link, contact QR fallback)
  - Restore Backup (`.ceb` file picker, password dialog, progress view)
  - Share-to-Chat sheet & QR scanner overlay

---

## Screenshots

| Welcome | Invite & Account Setup | Chats |
| :---: | :---: | :---: |
| ![Welcome](docs/screenshots/welcome.png) | ![Onboarding Auth](docs/screenshots/onboarding-auth.png) | ![Chats](docs/screenshots/chats.png) |

| Chat (Dark) | Voice & Video Call | Invite a Friend |
| :---: | :---: | :---: |
| ![Chat](docs/screenshots/chat.png) | ![Call](docs/screenshots/call.png) | ![Invite a Friend](docs/screenshots/invite.png) |

| Settings | Restore Backup | Share to Chat |
| :---: | :---: | :---: |
| ![Settings](docs/screenshots/settings.png) | ![Restore Backup](docs/screenshots/backup.png) | ![Share to Chat](docs/screenshots/share.png) |

---

## Tech Stack

- **Gradle** 9.6.0 & **Android Gradle Plugin** 9.5.3 (Kotlin DSL + Version Catalog)
- **Kotlin** 2.5.0 (built-in AGP support)
- **Jetpack Compose** BOM 2026.12.00 · **Material 3** 1.5.0 · **Navigation 3** 1.2.2 · **Coil 3** 3.7.0
- **SDK**: `minSdk 26` · `targetSdk 36` · `compileSdk 37.2`
- **Core Messaging**: Existing `XmppConnectionService`, OMEMO, and WebRTC Jingle RTP stack bridged reactively into Compose via StateFlow

---

## Building & Testing

```bash
# Build debug & release APKs (conversationsFree flavor)
./gradlew assembleConversationsFreeDebug assembleConversationsFreeRelease

# Run unit tests
./gradlew testConversationsFreeDebugUnitTest
```

> **Note**: The `conversationsPlaystore` flavor requires an untracked `src/conversationsPlaystore/res/values/push.xml` defining `app_server`. Use `conversationsFree` for local development builds.

---

## Attribution & License

- Snikket for Android is based on [Conversations](https://conversations.im/) by Daniel Gultsch ([https://codeberg.org/iNPUTmice/Conversations](https://codeberg.org/iNPUTmice/Conversations)).
- Copyright (c) 2014–2025 Daniel Gultsch and Snikket Community Interest Company.
- Snikket and the Snikket logo are trademarks of Snikket Community Interest Company.
- Licensed under **GPL License Version 3**.
