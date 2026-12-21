## v1.7.0 — GlassKit rebrand, 12-tool toolbox, bottom tabs, water glass theme

### 🏷️ Renamed to GlassKit
Unique name for a multi-tool app. Display name updated across EN/BN strings (app label, notification, accessibility service, tile, toasts). Package name unchanged → in-place update preserved.

### ✂️ AI Assistant removed
The action that opened an external AI app is gone: `ActionItem.AI`, `launchAssistant()`, icon, strings, `DEFAULT_ACTIONS` entry, one-time migration logic, and manifest assistant `<queries>` all deleted. Smart order (internal usage learning) stays.

### 🧰 12 built-in tools (new `Toolbox.kt`)
| Tool | For |
|---|---|
| 🧮 Calculator (expression evaluator) | student / general |
| 🔄 Unit Converter (length, weight, temperature) | student / general |
| 🔐 Base64 Encode / Decode | hacker / developer |
| 🔑 Hash Generator (MD5, SHA-1, SHA-256) | hacker / developer |
| 🛡️ Password Generator (length slider) | hacker / general |
| 📋 JSON Formatter | developer |
| 🔗 URL Encode / Decode | developer / hacker |
| 🆔 UUID Generator | developer |
| ⏱️ Timestamp Converter | developer / hacker |
| 💯 Percentage Calculator | student / general |
| 🎲 Random Number Generator | student / general |
| 🎨 Color Picker (hex ↔ RGB) | developer |

Pure computation — no extra permissions, no network. Each tool opens a dialog with input + action + output.

### 🗂️ Bottom tab bar
Three tabs at the footer: **Tools · Settings · About** — each a dedicated scroll page with active-state highlight and rotation state restore. Settings keeps the full existing content; Tools shows the grid; About shows quick links + full GitHub profile.

### 🌊 Water Liquid Glass theme
- `ios_blue` → `#00ACC1` (light) / `#00BCD4` (dark) — aqua accent everywhere
- Hero gradient: teal `#00695C` → cyan `#00BCD4`
- Section headers, switches, sliders all follow the water palette

### 📖 Repository beautified
README rewritten: new title/tagline, badges, v1.7.0 What's-new, updated feature grid (tools + tabs rows), complete project structure, MIT attribution to GlassKit.

### Verification
- 38 XML parse ✓ · EN/BN parity ✓ · all `R.string`/`R.drawable` resolve ✓
- 0 AI leftovers ✓ · 12 tools registered ✓ · brace/paren balance ✓
- versionCode 8 / `"1.7.0"`
