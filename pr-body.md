## v1.9.0 — real iPhone Calculator, iOS tool icons, iOS polish

### 🧮 Real iPhone Calculator
Complete rebuild of the Calculator tool to match the iOS app:
- **Black canvas**, circular keys in a 4×5 grid with a wide `0` pill
- **Key colors**: digits `#333333`, functions AC/C · +/− · `%` in `#A5A5A5` (black text), operators `÷ × − + =` in `#FF9F0A`
- **Active-operator inversion** — pressed operator flips to white/orange and *stays* inverted while the next operand is typed (iOS behavior)
- Right-aligned display that auto-shrinks (52→40→30 sp at 9/12 chars)
- Full state machine: chained operations, `=` with repeat, `+/−`, `%`, AC↔C label swap, 12-digit entry cap, Error state
- Share-text prefill runs the expression through `ExprEvaluator` so shared math opens as a result
- Dialog widened to 92% of screen so the keys stay perfect circles

### 🎨 iOS tool icon tiles
- 16 hand-drawn 24dp vector glyphs (calculator, swap arrows, `#`, shield, braces, globe, ID card, clock, %, dice, droplet, sliders, magnifier, A, stopwatch, `=` box) — white strokes on **52dp rounded-square tiles** in the iOS system palette (green/blue/indigo/orange/red/purple/cyan/gray/pink/teal…)
- `Tool` gains `icon` + `color`; `toolCard` swaps emoji for the Settings.app-style squircle
- Emoji retained in the share-chooser labels

### ✨ iOS polish
- 1dp **hairline** above the bottom tab bar (removed elevation)
- **Pill search field** with leading tinted magnifier (`ic_search`)
- Dialog **text buttons tinted** to the water-glass accent (`ios_blue`)

### Verification
- 55 XML parse ✓ (38 + 17 new drawables) · EN/BN parity ✓ · all `R.string`/`R.drawable` resolve ✓
- 16 `ic_tool_*` on disk, all referenced ✓ · brace balance ✓ · calculator symbol audit ✓
- versionCode **10** / `"1.9.0"`
