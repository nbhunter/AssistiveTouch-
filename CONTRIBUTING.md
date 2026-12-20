# Contributing to AssistiveTouch

Thanks for your interest in making the floating button better! 🙌

## Getting started

1. Fork and clone the repository.
2. Open the project in **Android Studio** (Ladybug or newer) and let Gradle sync.
3. Create a feature branch from `main`:
   ```bash
   git checkout -b feature/my-change main
   ```

## Building locally

```bash
./gradlew assembleDebug      # debug APK
./gradlew assembleRelease    # release APK (falls back to debug signing)
```

The APK lands in `app/build/outputs/apk/`.

## Guidelines

- **Design first**: everything should feel like iOS — Liquid Glass surfaces,
  grouped inset lists, springy animations, SF-style typography.
- **Never break keep-alive**: the service must survive boot, swipe-away and
  OEM battery killers. Test `BootReceiver`, `KeepAliveReceiver` and
  `START_STICKY` paths when touching the service.
- **No new permissions** without opening an issue to discuss them.
- Keep the dependency surface small (currently only AndroidX + Material).
- Match the existing Kotlin style: explicit types where helpful, KDoc on
  public behaviour, no `!!` on nullable platform values.

## Pull requests

- One logical change per PR.
- Describe *what* changed and *why*, plus how you tested it on a device.
- Make sure `CI / Build debug APK` is green before requesting a review.

## Reporting bugs

Open an issue with:

- Device + Android version
- Steps to reproduce
- Whether the floating button, accessibility service or boot start is affected
