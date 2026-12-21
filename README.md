<p align="center">
  <img src="docs/overlay-mockup.png" alt="GlassKit Liquid Glass floating button" width="320" />
</p>

<h1 align="center">GlassKit</h1>

<p align="center">
  <b>Free water Liquid Glass toolkit — floating control + 12 built-in tools.</b><br/>
  A floating glass orb that never dies: starts at boot, survives swipe-away, always one tap away.
  Plus a toolbox for hacker, student, developer &amp; everyone.
</p>

<p align="center">
  <a href="https://github.com/nbhunter/AssistiveTouch-/actions/workflows/ci.yml"><img src="https://github.com/nbhunter/AssistiveTouch-/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/nbhunter/AssistiveTouch-/releases/latest"><img src="https://img.shields.io/github/v/release/nbhunter/AssistiveTouch-" alt="Release" /></a>
  <img src="https://img.shields.io/badge/API-26%2B-brightgreen" alt="Android API 26+" />
  <img src="https://img.shields.io/badge/Kotlin-1.9.24-7F52FF" alt="Kotlin" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT License" /></a>
</p>

---

## ✨ Features

| | |
|---|---|
| 🫧 **Fully Liquid Glass UI** | Every surface — orb, menu, chips — is hand-painted glass: radial sheen, specular arcs, refractive borders, real cross-window blur on Android 12+. |
| 📱 **100 % iOS design** | Iconic AssistiveTouch orb, dark frosted menu squircle, grouped inset settings with iOS toggles, sliders and checkmarks. |
| 🎈 **Draggable floating button** | Grab the orb anywhere, fling it to either edge — it springs into place and remembers its position. |
| 🎯 **Gestures** | Assign **double-tap** and **long-press** on the orb to any action (screenshot, lock, …) — timings adjustable (200–1000 ms), single tap still opens the menu. |
| 🌗 **Idle Opacity** | The orb dims itself after 3 s of inactivity and wakes up on the next touch (iOS behavior, level adjustable). |
| 🎨 **Themes & shine** | Classic Glass / Neon Glow / Minimal orb styles, 6 accent colors, and a live rotating Liquid Glass shine. |
| 📱 **Full-screen menu** | One tap opens a full-screen glass page with a large icon grid (or keep the compact panel — your choice). |
| ↔️ **Custom menu order** | ↑/↓ arrows in *Actions* rearrange the menu like iOS *Customize Top Level Menu* — most-used first. |
| 🔦 **Flashlight** | One-tap torch from the menu — no permission needed on modern Android. |
| ☀️ **Brightness slider** | Device brightness from *General* (one-time special grant, then drag). |
| ⏰ **Scheduled hours** | Auto show/hide inside a daily window (e.g. 08:00–22:00) — plus landscape auto-hide and a per-app hide list. |
| 💾 **Backup & restore** | Export and re-import every setting as a JSON file with two taps. |
| 🧩 **Customizable menu** | Home · Back · Recents · Notifications · Control Center · Lock Screen · Screenshot · Volume — toggle every action you want. |
| 📲 **App shortcuts** | Pin up to 4 favorite apps into the menu with their real icons — one tap launches them. |
| ⚡ **System actions** | Real global actions via a lean accessibility service (no screen content is ever read). |
| 🧰 **16 built-in tools** | iPhone-style Calculator, Unit Converter, Base64, Hash (MD5→SHA-512), Password, JSON, URL, UUID, Timestamp, Percentage, Random, Color, Base Converter, Regex, Text Utilities, Stopwatch — iOS icon tiles, searchable, most-used first. |
| 📤 **Share to tool** | Share text from any app → route it into the right tool instantly. |
| 🗂️ **Bottom tab bar** | Tools · Settings · About — three tabs at the footer, water-glass styled. |
| 🔄 **In-app updates** | New releases install from inside the app — check, download, update without uninstalling. |
| 🟦 **Quick Settings tile** | Toggle the button straight from the status bar shade, like a first-class system control. |
| 🔔 **Notification actions** | *Settings* and *Hide button* actions live in the persistent notification. |
| 🔋 **Always alive** | Foreground service + `START_STICKY` + 15-min keep-alive alarm + swipe-away recovery + screen-on self-heal. |
| 🚀 **Boots itself** | `BOOT_COMPLETED` receiver restores the button the moment the phone turns on — nothing to do manually. |
| 🌗 **Dark mode native** | Follows the system theme everywhere, including the overlay. |
| 🌏 **English + বাংলা** | Full Bengali localization for Bangladeshi users. |
| 🔋 **Battery friendly** | Optional battery-optimization exemption prompt; no wakelocks, no polling loops. |

<p align="center">
  <img src="docs/settings-mockup.png" alt="iOS-style settings screen" width="320" />
</p>

## 🆕 What's new in v1.11.0

- 📷 **QR Code tool** — generate QR images from any text or URL (ZXing,
  shareable as PNG through the system share sheet) and **scan live** with
  a full-screen iOS-style camera scanner (CameraX preview + on-device
  ZXing decode, corner-bracket reticle, runtime permission card). Scan
  results can be copied or opened as a link — and shared text now feeds
  straight into the tool.
- 🧮 **Calculator history tape (iOS 18)** — the ☰ button opens a history
  panel: every calculation is recorded as `expression = result` (kept
  across sessions, newest first, capped at 50). Tap an entry to reload
  its result, long-press to delete one, Clear to wipe all.
- 🧭 **Tab bar minimises on scroll (iOS 26)** — scroll down and the
  floating capsule slides away to focus on content; scroll up and it
  fluidly returns, exactly like the Liquid Glass behaviour Apple
  introduced in iOS 26.

## 🆕 What's new in v1.10.0

- 📱 **Full-page tools** — every tool now opens as its own screen with an
  iOS navigation bar (back chevron, centred bold title, hairline) instead
  of a dialog. The Calculator gets a full-bleed black page with a black
  status bar, and the stopwatch releases its timer when the page closes.
- 🧭 **Floating iOS 26 tab bar** — the tab bar is now a detached capsule
  pinned above the bottom edge (inset, 28dp corners, hairline border,
  soft elevation) following Apple's Liquid Glass layered layout, with
  brand-blue selection.
- ⚙️ **Settings-style icon rows** — value rows wear a white glyph on a
  rounded single-colour tile (Appearance, Data and About sections),
  matching the iOS Settings grid.
- 🎨 **New app icon** — redesigned launcher icon: a single centred white
  droplet with a shine over a teal→cyan gradient (HIG: simple, opaque,
  one focus, no words).

## 🆕 What's new in v1.9.0

- 🧮 **Real iPhone Calculator** — black canvas, circular keys, gray
  function row (AC/C, +/−, %), orange operators with the active-key
  inversion, wide 0 key, right-aligned auto-shrinking display, chained
  operations, `=` repeat and shared-text prefill.
- 🎨 **iOS tool icons** — every tool card now wears an SF-style white
  glyph on a coloured squircle tile (16 hand-drawn vectors, iOS system
  palette) instead of emoji.
- ✨ **iOS polish** — hairline above the tab bar, pill-shaped search
  field with magnifier, tinted dialog text buttons.

## 🆕 What's new in v1.8.0

- 📤 **Share to any tool** — pick GlassKit from any app's share sheet and
  route the text straight into Calculator, Base64, Hash, JSON, URL,
  Regex, Text Utilities and more (10 text-capable tools).
- 🔍 **Tool search** — live filter on the Tools tab; finds any of the 16
  tools in two taps.
- 📈 **Most-used sorting** — the grid floats the tools you open most to
  the top (backed up with Settings).
- 🔢 **Base Converter** — DEC / HEX / OCT / BIN in one shot (`0x`/`0b`
  prefixes accepted).
- 🔎 **Regex Tester** — pattern + sample, match list with count.
- 📝 **Text Utilities** — UPPER / lower / Title / Trim plus word, char
  and line counts.
- ⏱️ **Stopwatch** — start / pause / reset / laps, hundredths precision.
- 🔑 **SHA-512** — added alongside MD5, SHA-1 and SHA-256.

## 🆕 What's new in v1.7.0

- 🏷️ **Renamed to GlassKit** — a unique name for a unique multi-tool app.
- 🧰 **12 built-in tools** — Calculator, Unit Converter, Base64, Hash
  Generator, Password Generator, JSON Formatter, URL Codec, UUID,
  Timestamp, Percentage, Random Number, Color Picker — for hacker,
  student, developer &amp; everyone. Pure computation, no extra permissions.
- 🗂️ **Bottom tab bar** — Tools · Settings · About at the footer, with
  dedicated pages for each.
- 🌊 **Water Liquid Glass theme** — aqua/teal accent throughout, teal→cyan
  hero gradient, free water glass aesthetic.
- ✂️ **AI Assistant removed** — the action that opened an external AI app
  is gone (smart order stays, it's internal only).
- 📖 **Repository beautified** — README rewritten with badges, feature
  grid and clearer structure.

## 🆕 What's new in v1.6.0

- 🤖 **AI Assistant** — new menu action that opens the device's assistant
  (`ACTION_ASSIST`, voice-command fallback); enabled by default.
- 🧠 **AI smart order** — the menu learns your habits: most-used actions
  float to the top (toggle in *Actions*; counts back up with Settings).
- ✂️ **Copy / Cut / Paste removed** — the text-editing actions are gone
  from the menu, executor, strings and icons.
- 🎨 **Fresh interface** — indigo→violet gradient hero banner with a live
  version chip, accent-colored section headers, tidier spacing.
- 👤 **About & developer page** — in-app screen with your live GitHub
  profile: avatar, bio, repo/follower stats and a profile button (cached
  for offline).
- 🔄 **In-app updates** — checks GitHub Releases on launch and from
  *Settings → Data → App update*: dialog → download → system installer.
  Stable signing keeps it an in-place update (never uninstall); one-time
  "install unknown apps" grant per source.

## 🆕 What's new in v1.5.0

- 🗑️ **Dynamic Island removed** — Android's status bar sits above app
  overlays, so the pill was unreliable across devices. The orb keeps the
  spotlight.
- 🔦 **Flashlight** — new menu action; `setTorchMode()` needs **no
  permission** on modern Android, so it just works (turns off with the
  service).
- ↔️ **Reorder the menu** — ↑/↓ arrows on every action in *Actions* rearrange
  the menu exactly like iOS *Customize Top Level Menu* (order is saved and
  backed up).
- ☀️ **Brightness slider** — control device brightness from *General*; one
  special "modify system settings" grant (a single toggle in the system
  page), then drag freely.

## 🆕 What's new in v1.4.0

- 📱 **Full-screen menu** — tapping the orb now opens a full-screen Liquid
  Glass page (large icon grid, all actions & shortcuts), iOS-sheet style.
  Switch back to the classic compact panel anytime under *Appearance*.
- 🏝️ **Dynamic Island** — an iPhone-style black pill at the top centre with
  live **time + battery**: tap to expand into a card with a big clock, date
  and **3 quick actions**; every menu action confirms itself with an
  island-style icon flash. Toggle under *Appearance*.
  *(Removed in v1.5.0 — Android status bars sit above app overlays, making
  the pill unreliable across devices.)*

## 🆕 What's new in v1.3.0

- ✂️ **Text actions** — **Copy · Cut · Paste** right from the orb, acting on the
  text field you're editing (the selection-toolbar editing, without chasing
  tiny handles). Only accessibility *actions* are used — no text is ever read.
- 🔑 **Updates install over each other** — releases now share one stable
  signing key, so installing a new version **keeps your settings**; no more
  uninstalling before every update. *(Coming from v1.2.0 or older? uninstall
  once — old builds had a different key each time — then never again.)*

## 🆕 What's new in v1.2.0

*Research-driven upgrade against iOS 26 AssistiveTouch and the top Android float-button apps*

- 🌗 **Idle Opacity** — the orb dims after 3 s idle and brightens on touch (level adjustable)
- 🎨 **3 orb themes** — Classic Glass / Neon Glow / Minimal, each with a **live rotating shine**
- 🖌️ **Accent colors** — blue, purple, pink, green, orange, white
- ⏰ **Scheduled hours** — auto show/hide inside a time window (overnight supported)
- 📱 **Hide in landscape** — steps aside for media & games automatically
- 🚫 **Per-app hide list** — keep the orb out of chosen apps
- ⏱️ **Adjustable gestures** — double-tap window (200–500 ms) & long-press (300–1000 ms)
- 🔇 **Mute action** — one-tap ringer toggle (normal ↔ vibrate)
- 💾 **Backup & restore** — export/import all settings as JSON

## 🆕 What's new in v1.1.0

- 🎯 **Gestures** — double-tap & long-press on the orb, each mapped to any action
- 📲 **App shortcuts** — up to 4 favorite apps inside the menu, with their real icons
- 🟦 **Quick Settings tile** — one-tap toggle from the notification shade
- 🔔 **Notification actions** — *Settings* / *Hide button* right in the shade
- 🔄 **Screen-on self-heal** — the overlay re-attaches itself after OEM killers
- 🌏 **বাংলা (Bengali) localization** — complete Bengali UI

## 📥 Download

Grab the latest APK from the **[Releases](https://github.com/nbhunter/AssistiveTouch-/releases/latest)** page
or build it yourself:

```bash
git clone https://github.com/nbhunter/AssistiveTouch-.git
cd AssistiveTouch-
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

## 🛠️ One-time setup (3 taps)

1. **Display over other apps** → allow the floating button.
2. **Accessibility → GlassKit actions** → enable, so Home / Back / Recents / Lock / Screenshot work.
3. *(Recommended)* **Ignore battery optimization** + allow notifications, so no OEM can quietly kill it.

That's it — after this the button starts itself on every boot.

> **Updating:** from v1.3.0 on, new versions install directly over the old one
> and **keep all your settings** — never uninstall first. If you're coming
> from v1.2.0 or older, uninstall that build **once** (it was signed with a
> different key each release), then updates are seamless forever after.

## 🔁 How it stays alive

```
BOOT_COMPLETED ─┐
MY_PACKAGE_REPLACED ─┤
15-min alarm ────────┼──► KeepAlive.ensureRunning() ──► AssistiveTouchService (FGS, START_STICKY)
onTaskRemoved ───────┤        │
app opened ──────────┘        └── respects: master switch + overlay permission
```

- **Foreground service** (`specialUse` type) with a low-priority silent notification.
- **START_STICKY** restarts it after crashes / low-memory kills.
- **Inexact repeating alarm** re-checks it every ~15 minutes while idle.
- **Boot receiver** brings it back after reboots and app updates.

## 🗂️ Project structure

```
app/src/main/java/com/assistivetouch/app/
├── MainActivity.kt                 # tabbed UI: Tools · Settings · About
├── Toolbox.kt                      # 12 built-in tools (calc, hash, base64, …)
├── AboutActivity.kt                # developer GitHub profile page
├── SettingsStore.kt                # preferences (size, gestures, actions, shortcuts…)
├── actions/
│   ├── ActionItem.kt               # menu actions (id, label, icon, min API)
│   ├── MenuEntry.kt                # menu model: system action or app shortcut
│   └── ActionExecutor.kt           # global actions, volume, settings deep-links
├── overlay/
│   ├── AssistiveTouchRoot.kt       # touch, drag, gestures, expand/collapse state machine
│   ├── LiquidGlass.kt              # canvas painters for the glass surfaces
│   ├── GlassButtonView.kt          # the floating orb
│   └── MenuPanelView.kt            # frosted menu grid with staggered pop-in
├── service/
│   ├── AssistiveTouchService.kt    # foreground service + window management + self-heal
│   └── AssistiveAccessibilityService.kt
├── tile/
│   └── AssistiveTileService.kt     # Quick Settings toggle tile
├── util/
│   ├── KeepAlive.kt                # alarm + liveness helpers
│   ├── ScheduleManager.kt          # daily show/hide window
│   ├── UpdateChecker.kt            # in-app release check + install
│   └── Ui.kt                       # toast / dp helpers
└── receiver/
    ├── BootReceiver.kt             # auto-start on boot / update
    └── KeepAliveReceiver.kt        # periodic liveness check
```

## 🚀 Releasing an APK (GitHub Actions)

CI builds a debug APK on every push to `main`. To publish a release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The **Release APK** workflow then:

1. builds `assembleRelease` on JDK 17,
2. signs it — with your keystore if the optional repository secrets
   (`RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
   `RELEASE_KEY_PASSWORD`) are set, otherwise with the debug key,
3. publishes a GitHub Release with `AssistiveTouch-v1.0.0.apk` attached.

## 🤝 Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) — design-first PRs that keep the
keep-alive guarantees intact are especially welcome.

## 📄 License

[MIT](LICENSE) © GlassKit contributors

---

<p align="center">
  Made with ❤️ for Android · Free water Liquid Glass
</p>
