## v1.6.0 — AI features, copy/cut/paste removal, UI refresh, About page, in-app updates

### 🤖 AI features
- **AI Assistant action** — one tap launches the device assistant (`Intent.ACTION_ASSIST`, `ACTION_VOICE_COMMAND` fallback; toast when none is installed). `<queries>` entries added for API 30+ package visibility. New sparkle icon, **enabled by default** (one-time migration adds it to existing installs).
- **AI smart order** — every menu tap records a usage count (`usage_counts` JSON in prefs); with the toggle atop the Actions section (default on) the menu floats your most-used actions to the top, ties keep the manual ↑/↓ order. Usage + toggle back up into Settings export/import.

### ✂️ Copy / Cut / Paste removed
- ActionItem entries, the `textAction()` accessibility path, 3 icons, and all EN/BN strings deleted. Old backups containing `copy`/`cut`/`paste` ids still import cleanly (stale ids are filtered everywhere).

### 🎨 Interface refresh
- Indigo→violet **gradient hero banner** with app name, live `vX.Y.Z` chip and tagline (light + dark safe).
- Section headers restyled: uppercase, bold, letterspaced, accent blue.

### 👤 About & developer page
- New `AboutActivity` (in-app, reached from *About → About & developer*): live GitHub profile from `api.github.com/users/nbhunter` — avatar (circular), name, bio, public repos / followers / following stats, "Open GitHub profile" button — with SharedPreferences cache + static offline fallback, plus an app info card (name, version, license).

### 🔄 In-app updates
- Background release check on app launch + **Settings → Data → App update** row: compares `api.github.com/.../releases/latest` tag vs installed `versionName`.
- Dialog → downloads APK to `filesDir` → `FileProvider` (`${applicationId}.fileprovider`, `res/xml/file_paths.xml`) → system installer (`FLAG_GRANT_READ_URI_PERMISSION`).
- `REQUEST_INSTALL_PACKAGES` gate: `canRequestPackageInstalls()` checked; if missing, toast + `ACTION_MANAGE_UNKNOWN_APP_SOURCES` deep link, then tap Update again.
- Safe by construction: HTTPS from GitHub + Android refuses updates whose signer differs from the installed app; our stable release key keeps it an **in-place update — never uninstall**. Once-per-version dismissal for the auto-prompt.

### Housekeeping
- Manifest: `INTERNET`, `REQUEST_INSTALL_PACKAGES`, assistant `<queries>`, AboutActivity, FileProvider.
- versionCode 7 / versionName `1.6.0`; README What's-new + feature rows.
- Verified: 36 XML parse, EN/BN parity, every `R.string`/`R.drawable` resolves, all 12 ActionItem entries have string+drawable, no copy/cut/paste leftovers, brace/paren balance.
