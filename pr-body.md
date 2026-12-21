## v1.8.0 — share-to-tool, search + most-used, 4 new tools, SHA-512

**Research-first** (standing workflow): surveyed top 2026 toolbox apps — Utility Toolbox (22 tools, search + category chips), OmniTools (most-used sorting), Cosmovex dev toolkit (base conversion, regex, SHA-512, on-device processing), plus Android `ACTION_SEND` docs for share-in. Scope picks the high-value, fully-offline items.

### 📤 Share to any tool
`ShareActivity` (translucent, `exported`) catches `ACTION_SEND` / `text/plain` from any app's share sheet → MainActivity pops **"Process shared text with…"** listing the **10 text-capable tools** (Calculator, Base64, Hash, JSON, URL, Timestamp, Color, Base Converter, Regex, Text Utilities) → chosen tool opens **prefilled** via the one-shot `Toolbox.pendingInput` channel.

### 🔍 Search + 📈 most-used sorting
- Live `EditText` filter on the Tools tab — grid-only rebuild so focus/cursor survive.
- `SettingsStore.tool_usage` counts (export/import included); `Toolbox.sortedFor()` floats frequent tools to the top, default order as tie-break. Usage recorded on card tap and share-chooser pick.

### 🆕 4 new tools (12 → 16)
| Tool | Notes |
|---|---|
| 🔢 Base Converter | DEC/HEX/OCT/BIN in one shot; accepts `0x`/`0b` prefixes |
| 🔎 Regex Tester | pattern + sample → match list with count; invalid-pattern error surfaced |
| 📝 Text Utilities | UPPER / lower / Title / Trim + word·char·line stats |
| ⏱️ Stopwatch | start/pause/reset/lap, hundredths, `Handler` cleaned up on dismiss |

### 🔑 SHA-512
Hash tool now has MD5 / SHA-1 / SHA-256 / **SHA-512** across two button rows.

### Verification
- 38 XML parse ✓ · EN/BN parity ✓ (3 new strings) · all `R.string`/`R.drawable` resolve ✓
- 16 registry entries, every `::show*` function defined ✓ · `textCapable ⊆ registry` ✓
- Brace/paren balance (string-aware) on all 4 touched files ✓
- versionCode **9** / `"1.8.0"`
