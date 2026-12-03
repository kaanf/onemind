# Design system

Extracted from the **Cross-platform** page of the design canvas. Implement these as tokens in
the shared UI module (`mobile/`), never as literal values in screens.

Implemented in `mobile/core/designsystem` (`com.onemind.core.designsystem.theme`): wrap the UI in
`OneMindTheme { … }` and read `OneMindTheme.colors`, `.typography`, `.radius` and `.spacing`.

Only a **light theme** is designed. Dark theme is not designed yet (open question); still,
define colors as semantic tokens so a dark palette can be added later.

## Color tokens

| Token                    | Value      | Use |
|--------------------------|------------|-----|
| `background`             | `#F7F7F5`  | App background (warm off-white) |
| `surface`                | `#FFFFFF`  | Cards, tab bar, inputs |
| `surfaceSubtle`          | `#FAFAF8`  | Full-width button at the bottom of a card (*All receipts*) |
| `border`                 | `#E7E7E3`  | Card borders, tab bar top border |
| `borderStrong`           | `#E2E2DE`  | Inputs, outline buttons, chips |
| `divider`                | `#EFEFEC`  | Row separators inside cards |
| `surfaceMuted`           | `#F1F1EE`  | Chips, free table tile, source chips, quiet heat cell |
| `textPrimary`            | `#14161A`  | Main text, dark tiles, selected chip background |
| `textSecondary`          | `#696E77`  | Labels, meta, inactive tab (canvas `#6B7079`, darkened for WCAG AA) |
| `textTertiary`           | `#5C626C`  | Table row labels |
| `textPlaceholder`        | `#8A8F98`  | Input placeholder (decorative only) |
| `iconMuted`              | `#9BA0A8`  | Dashed/waiting icons, neutral swatches |
| `accent`                 | `#4F46E5`  | Primary buttons, active tab bar, highlights, links |
| `accentPressed`          | `#3730A3`  | Pressed/hover accent |
| `accentSoft`             | `#EEF0FD`  | Hint/insight card background |
| `onAccent`               | `#FFFFFF`  | Text on accent |
| `positive`               | `#15803D`  | Positive deltas, done states |
| `positiveSurface`        | `#ECFDF3`  | Positive delta badge background (*+12.4% vs last Friday*) |
| `negative`               | `#DC2626`  | Risk dots, negative swatch |
| `negativeText`           | `#B91C1C`  | Risk text (*Runs out Sat*), below-par meta |
| `negativeSurface`        | `#FEF2F2`  | Loss badge and icon box background |
| `warningText`            | `#B45309`  | Price changes, unmatched lines |
| `warningStrongText`      | `#92400E`  | Text on warning background |
| `warningSurface`         | `#FFFBEB`  | Variance warning background |
| `warningBorder`          | `#FDE68A`  | Warning card border |
| `selection`              | `#F59E0B`  | Selected tile / heat cell outline |
| `chartMuted`             | `#D5D7DB` (`chartMutedStrong` `#C9CCD1`) | Non-highlighted bars |
| `chartFuture`            | `#EEEFF1`  | Future hours |

Heat ramp (Hourly patterns, 7 steps): `#F1F1EE, #E0E2F8, #C4C8F3, #9AA0EC, #6B71E3, #4338CA, #312E81`.
Tables ramp (6 steps): `#F1F1EE, #E0E2F8, #C4C8F3, #9AA0EC, #6269E1, #4F46E5` (white text from
step 5; step 5 is canvas `#6B71E3` darkened for WCAG AA).

Accent theme options in the design: `#4F46E5` (indigo, default), `#14161A`, `#0F766E`, `#9F1239`.
Treat accent as a single token so it can be switched.

## Typography

- **Inter** (400, 500, 600) for UI. **Inter Tight** (500, 600, 700) for screen titles and large
  figures. Bundled as static TTFs (OFL, licenses in `mobile/core/designsystem/licenses/`).
- Tabular numerals everywhere numbers align (`font-feature-settings: 'tnum'`), plus `cv11`.
- Bundle the fonts in the app (Compose resources); do not load from the network.
- Material typography slots are mapped to the same bundled Inter / Inter Tight styles; inherited
  text and Material controls must not fall back to the platform font. Staff summary tiles use
  `Overline` (11/600 labels, Inter Tight 22/600 figures), with `fitValue` for currency-bearing
  totals in narrow columns; fitting changes size, never the font family or the formatted value.

Line height: where the table names none, it is the canvas's `line-height: normal`, which for Inter and
Inter Tight is the fonts' own ascent + descent, **1.21** of the size. The canvas sets its own only on
hero figures, auth titles and wrapping paragraphs. A text line is never shorter than the font itself,
so a one-line figure set tighter than 1.21 (`display*`) takes `Modifier.figureLine(style)`: the box is the
style's line height, as in CSS, and the glyphs overhang it centred. Skeleton text lines do the same.

| Style          | Size / weight             | Use |
|----------------|---------------------------|-----|
| `displayLarge` | Inter Tight 40 / 600, letter-spacing −0.03em, line height 1 | Hero figure on Today (*48 320 Kč*) |
| `display`      | Inter Tight 36 / 600, −0.03em, line height 1.05 | Hero figures (*312 480 Kč*, *22 410 Kč*) |
| `displaySmall` | Inter Tight 30 / 600, −0.02em | Figure in a detail card (*87 sold*) |
| `title`        | Inter Tight 28 / 600, −0.02em | Screen titles on tabs (*Today*) |
| `figure`       | Inter Tight 22 / 600      | Stat tile values (*18:40*, *3 940*) |
| `headline`     | Inter 17 / 600            | Detail screen titles, card titles |
| `bodyLarge`    | Inter 16 / 400, line height 1.5 | Lead paragraph and input text on sign-in |
| `body`         | Inter 15 / 400–500        | Rows and single-line text; section titles 15 / 600 |
| `paragraph`    | Inter 15 / 400, line height 1.5 | Text that wraps: sign-in supporting text, messages, chat text |
| `bodySmall`    | Inter 13–14 / 400–500     | Secondary rows, buttons in chips |
| `note`         | Inter 13 / 400, line height 1.45 | Callouts and hints that wrap |
| `caption`      | Inter 12 / 400            | Meta lines |
| `overline`     | Inter 11 / 600–700, letter-spacing 0.08em, UPPERCASE | Section labels (*PAID SO FAR*, *TONIGHT'S BRIEFING*) |
| `tabLabel`     | Inter 11 / 500 (active 600) | Tab bar |
| `chartLabel`   | Inter 10 / 400            | Chart value and axis labels (bar values, heatmap hours) |
| `label`        | Inter 13 / 500            | Field and group labels (*Work email*, *Code*) |
| `labelLarge`   | Inter 14 / 500            | Row amounts (02a gross); the venue pill name as 14 / 600 |
| `button`       | Inter 16 / 600            | Button text |
| `brand`        | Inter Tight 20 / 700, −0.02em | *OneMind* wordmark next to the brand mark |

## Shape and spacing

- Screen side padding **20** (also on sign-in, where the canvas shows 24). Gap between sections
  **14–16**. Row gap in cards **12**.
- Full-screen flows without a tab bar (sign-in, update): top **48**, bottom **32**; blocks of a form
  **28** apart; title to supporting text **8**; top bar with back button **56** high
  (`OneMindTheme.spacing.screenTop`, `screenBottom`, `blockGap`, `textGap`, `topBarHeight`).
- Radius: cards **16**, inner panels **14**, buttons and inputs **12**, chips **10**, small tags
  **6–8**, checkboxes **7**, table tiles **10**, heat cells **5**.
- Card: `surface` + 1 px `border`, no shadow. As in CSS, the border sits outside the padding: content starts 1 + padding from the edge (21 for a 20-padded card), and bordered pills and buttons add the 1 to their side padding.
- Leading icon box in a list row (*Possible loss* on Today): **32** square, radius 8, icon **18**
  (`OneMindTheme.spacing.iconBoxSize`, `iconBoxIconSize`).
- Rows: min height 44–68 dp, separated by 1 px `divider`; the last row has no divider. Link rows on
  02 are **54** (`rowHeightLink`), by-type rows on 02c **60** (`rowHeightTall`).
- Charts: Today's hourly bars **52** high, gap 4; 02a's with value labels **88** (`chartHeightTall`),
  gap **5** (`barGapWide`). Selected-row marker on 02a **4×28**, radius 2 (`selectionMarkerWidth`,
  `selectionMarkerHeight`, `radius.marker`).
- Stacked share bar (02 card/cash, 02c by type): **10** high, segments **3** apart, radius **5**
  (`shareBarHeight`, `shareBarGap`, `radius.shareBar`). Legend swatches **10×10** radius 3 (02c) and
  **8×8** radius 2 (02) (`swatch`, `swatchSmall`, `radius.swatch`, `radius.swatchSmall`).
- Venue pill status dot **8**, `positive` (`statusDot`).
- Stock landing action tiles: minimum height **76** (`stockActionHeight`), panel radius **14**,
  icons **22** (`stockActionIconSize`), icon-to-label gap **6**. Location icon boxes are **36**
  (`locationIconSize`), radius **10**. Receiving locations have an `accentSoft` badge beside the
  name; below-par metadata uses `negativeText`. Stock value uses 15/600 dark text within the
  13 px secondary summary. Plain section headings keep their natural text height; headings with
  an action reserve its 44 dp touch area. The dev-only demo label remains visible.
- Card padding **18** top/bottom, 20 sides on *By payment* (02) and the 02a chart card (`cardPaddingTight`).
  Gaps: hero column **6** (`heroGap`), chart header **4** (`listGap`), name over meta **2** (`hairlineGap`);
  list rows **56** (`listRowHeight`).

## Components

| Component | Notes |
|-----------|-------|
| **Tab bar** | 5 items in the design, **4 in the first release** (no Assistant, `MVP_SCOPE.md`), icon 22 + label 11. Active: `textPrimary` + 28×3 accent bar on the top edge. White background, top border. Bottom inset for home indicator. |
| **Top bar (detail)** | 56 high, back button 44×44 (icon arrow), title 17/600 + subtitle 12. |
| **Segmented tabs** | Text tabs with 2 px accent underline on selection (*Hour/Day/Week/Month*, *Now/This week*, *Order plan/Idle stock/Count*). |
| **Chips (filter)** | 36 high, radius 10, touch target at least 48 × 48 (`minimumInteractiveComponentSize`); a chip row uses `Modifier.filterChipRow()` so it is laid out 36 high and the targets overhang it. Selected: `textPrimary` bg + white text. Unselected: white + `borderStrong`. |
| **Primary button** | 52 high (CTA) or 48, radius 12, accent bg. Disabled: `#E2E2DE`/`#E7E7E3` bg + secondary text. A dark (`textPrimary`) variant is used for final approve actions. |
| **Outline button** | White, `borderStrong` border, radius 10–12. |
| **Stepper** | − value + with 44 targets; used in S1 and S3. |
| **Fraction picker** | 4 equal toggle buttons *Full ¼ ½ ¾*. |
| **Stat tile** | Overline label + value; grid of 2–3 columns. |
| **List row** | Leading (avatar initials / swatch / dot / type badge), title + meta, trailing value(s), optional chevron. |
| **Avatar initials** | Initials (*TN*, *EP*) in a 40 × 40 rounded square (radius 12, `surfaceMuted`) in staff rows, as on the canvas; the dark 44 circle is the account button. |
| **Hint card** | `accentSoft` bg, sparkle icon in accent, bold lead sentence + body. Used for generated insights. |
| **Warning card** | `warningSurface` bg, 1 px `warningBorder`, warning icon in `warningText`, text `textPrimary` with a bold lead (canvas). Optional trailing arrow when it links. |
| **Bar chart** | Rounded bars (3 px), optional value labels, axis labels 10–11 px, highlight colors per rule. A bar without a value is an empty slot (no bar, no stub, no label), so it never reads as 0; a 0 draws the 2 px minimum. |
| **Heatmap** | Grid of buttons with accessible labels (*Sat 22:00, 54 guests*). **Touch target exception:** with 10 hour columns (17:00 to 02:00, canvas 02b) a cell is about 29 × 28 dp, so 44 × 44 is impossible; cells stay at least 24 × 24 (WCAG 2.5.8 AA), one tap handler on the cell area selects the nearest cell (no dead zones between cells, a drag still scrolls), and every cell is its own accessibility node with its spoken label. |
| **Floor plan** | Grid of table tiles; Bar spans the row; selected outline `selection`. |
| **Progress row** | Status icon (done ✓ green / running ring accent / waiting dashed), name, meta, optional progress bar 4 px. |
| **Checklist row** | Checkbox 24 (accent when checked), name with strike-through when done. |
| **Chat bubble** | User: dark bubble right, radius 16 16 4 16. Assistant: plain text + cards. Source chips under answers. |
| **Composer** | Attach button, input with accent border (1.5), send button 48 accent. |
| **OTP input** | 6 boxes 56 high, radius 12, focused box accent border. Tapping a filled box selects its digit (the next one typed replaces it, and in a full code the following digit is selected next, so digits are corrected in a row); tapping an empty box goes to the end. |
| **Text field** | Label 13 medium above; field 52 high, radius 12, white, `borderStrong` border, 1.5 accent border while focused; placeholder `textPlaceholder`. |

Icons: simple stroke icons (1.75–2 stroke, round caps), 22 px in the tab bar. Use one icon set
consistently (e.g. Lucide-like). Never emoji. In the app they are `OneMindIcons` (`ImageVector`s
built from the canvas SVG paths); add new ones there rather than adding an icon library.

### In code (`com.onemind.core.designsystem.components`)

| Component | Composable |
|-----------|------------|
| Card | `OneMindCard`, `OneMindListCard` (for rows) |
| Tab bar | `TabBar` + `TabBarItem` |
| Top bar (detail) | `DetailTopBar` |
| Segmented tabs | `SegmentedTabs` |
| Chips (filter) | `OneMindFilterChip` |
| Primary / outline button | `PrimaryButton` (`Accent`, `Dark`), `OutlineButton` |
| Stat tile | `StatTile` (`Compact` 12 + 16/600, `Tile` 12 + 18/600 for Today's live figures, `Overline`) |
| List row | `ListRow` (`trailingValueWeight`: Medium by default, SemiBold for *Possible loss* on Today) |
| Avatar initials | `AvatarInitials` |
| Delta / tag badge | `DeltaBadge` (`Positive`, `Negative`, `Neutral`; `weight` Medium for a tag such as *Peak 22:00*) |
| Hint card / warning card | `HintCard`, `WarningCard` |
| Bar chart | `BarChart` + `Bar` |
| Heatmap | `Heatmap` + `HeatmapRow`, `HeatCell` |
| Floor plan | `FloorPlan` + `FloorTile`, `TileTone` |
| Progress row | `ProgressRow` + `ProgressStatus` |
| OTP input | `OtpInput` |
| Text field | `OneMindTextField` |
| Inline error | `InlineError` (`negativeText`, 13, announced when it appears) |
| Brand mark | `BrandMark` (glass on a dark 36 box + wordmark, A1) |
| Venue button | `VenueButton` (white pill, 44 high, `borderStrong`, green status dot, name 14/600, side padding `pillPadding` 14; chevron `chevronSize` 12 with a click or `showChevron`) |
| Account button | `AccountButton` (initials 14/600 in a dark 44 circle, `onAccent` text; a person glyph `OneMindIcons.Account` when the user has no name) |
| Placeholder screen (temporary, not in the design) | `PlaceholderScreen`: tab title + one line, for tabs whose screen is not built yet |

Not built yet: **Stepper**, **Fraction picker**, **Checklist row** (with the stock screens, phase 6) and
**Chat bubble**, **Composer** (assistant, out of the first release).

## Motion and loading

- Motion tokens live in `OneMindMotion` (`core:designsystem/theme`): `SHORT_MILLIS` 150 (tab switch, chips),
  `MEDIUM_MILLIS` 250 (skeleton → content, expand), `LONG_MILLIS` 350 (screen push/pop), `SHIMMER_MILLIS` 1200 (one skeleton sweep);
  easing `EnterEasing` (emphasized decelerate), `ExitEasing` (accelerate), `StandardEasing`; specs
  `short()`, `medium()`, `enter()`, `exit()`, `gesture()` (linear, for a pop that follows a back gesture).
  No other `tween(…)` numbers in screens.
- Navigation (`OneMindNavHost`, the only NavHost setup: tabs and the auth gate): a push slides in from
  the right over the previous screen, which moves a quarter left. Every back (top-bar arrow, system back
  button, back gesture, iOS swipe) mirrors it: the screen slides out to the right on `enter()` and fades
  only at the end (`exit()`). During a back gesture the slide follows the finger (`gesture()`) and the
  dragged screen never fades (fully opaque), never Navigation's default predictive scale-and-fade; a
  gesture from the right edge (Android) slides the screen out to the left, with the finger. A gesture
  always slides, also back from a tab's first screen (the previous tab's screen is revealed underneath).
  A tab switch, and back from a tab's first screen to the previous tab by button, crossfade in 150 ms.
- Loading: a screen's Loading state has the loaded layout: the same cards and real labels, with
  `OneMindSkeleton` / `OneMindSkeletonText` blocks in the value slots (`chartMuted` with a shimmer: a
  lighter band, `chartMuted` 60% towards `surface`, sweeping left to right every `SHIMMER_MILLIS`; every
  block on screen is in step, as one light across the window; it follows the system animation scale, and
  with animations off the blocks stay still). The cards, titles and heights are the
  loaded ones (`OneMindSkeletonText` reserves an empty `Text` line of the value's style, so the slot is the value's
  height to the pixel; `StatTile(value = null)` shimmers its own value line), so only the values change when the
  answer arrives. Online, skeletons stay until the first answer; cached figures (ADR 0006 §1) show only
  when it fails or takes longer than `CachedFallbackDelay` (5 s), with their age (*Last updated 21:40*)
  at the bottom in the *Updated* line's place. Background polls, pull-to-refresh and coming back to a screen (tab switch,
  lock) keep the figures on screen; a scope or period change loads with skeletons again. A detail screen's top bar shimmers its
  subtitle line (`DetailTopBar(subtitleLoading = true)`) so the title doesn't move. `OneMindLoadingSlot(value, skeleton) { … }`
  crossfades a slot from skeleton to value in place (medium); numbers never count up (rule 2).
- Ripple: a clickable sits on the outermost shape after `clip(shape)` and covers it whole. Cards clip
  their content; `OneMindListCard` has no padding and each `ListRow` pads itself (16).

## Accessibility

- Touch targets ≥ 44 × 44.
- Contrast 4.5:1 for text (the palette above is chosen for this; check new colors). A test in
  `core:designsystem` checks the text tokens on their surfaces. Two canvas colours fell short and
  were darkened slightly, same hue (owner decision 2026-11-21): `textSecondary` `#6B7079` →
  `#696E77` (4.5:1 on `surfaceMuted`) and tables ramp step 5 `#6B71E3` → `#6269E1` (4.5:1 with white
  text). The canvas still shows the old values.
- Icon-only buttons have content descriptions (*Back to Sales*, *Send*, *Attach a document*).
- Heatmap cells and table tiles expose a spoken label with their value.
- Don't use color alone: risk rows have a dot **and** red text; variance has text too.
- Support dynamic type / font scaling without clipping hero figures.
