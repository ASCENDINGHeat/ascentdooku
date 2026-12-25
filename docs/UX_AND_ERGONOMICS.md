# UX, Gameplay Workflows & Phone Ergonomics

## Input Workflows

### Digit-First Mode (Default: `BoolPref.DIGIT_FIRST = true`)
- Tapping a keypad digit locks and highlights that digit across the board (same-digit cells, matching pencil-mark candidates, and optional cross-hatching).
- Tapping an editable empty cell places the locked digit (or toggles it as a pencil mark in Notes mode) **without deselecting** the locked digit.
- Tapping an editable cell that already holds the locked digit erases it (when not in Notes mode).
- Tapping a given cell switches the locked digit to that given's value.
- Dragging across cells multi-selects them; in Notes mode, tapping a digit toggles that pencil mark uniformly across all selected empty cells.

### Cell-First Mode (`BoolPref.DIGIT_FIRST = false`)
- Tap a cell first, then tap a keypad digit to place/note it. Long-pressing any keypad digit still toggles Digit-Lock on demand.

### Hybrid Erase (`GameViewModel.eraseSelected`)
- If Erase mode is active, tapping Erase turns it off.
- If Erase mode is off and the currently selected editable cell(s) have a digit or notes, Erase clears them once without entering sticky Erase mode.
- Otherwise (empty/given cell or nothing selected), Erase activates sticky Erase mode (clearing any locked digit) so subsequent cell taps erase directly.

## Solving Tools & Aids

Available in the primary toolbar, collapsible **Tools** strip (`GameToolsStrip`), and TopBar overflow menu:
- **Undo / Redo**: Bounded 150-step snapshot stack (`GameHistory`) preserving board, notes, cell colors, and focus cell.
- **Check Board**: Temporarily flashes user-placed digits that disagree with `puzzle.solution` for 2.5 seconds (or until next edit) without revealing answers or counting as a Coach hint.
- **Last Safe (`backtrackToLastSafeState`)**: Scans `GameHistory` backward to restore the most recent mistake-free snapshot (or starting givens) as a single undoable step.
- **Fill Singles (`fillNakedSingles`)**: Fills all current naked singles in one undoable step. Guarded against both peer conflicts and non-conflicting wrong digits, and re-checks `isPlacementValid` before each placement.
- **Auto-Notes / Clear Notes**: Computes legal candidates for all empty cells or clears all pencil marks in one undoable step.
- **5-Color Cell Marking & Clear Colors**: Editorial highlight swatches (`Warm Amber`, `Soft Sage`, `Sky Blue`, `Soft Rose`, `Lavender`) applied to single or drag-selected cells.
- **Checkpoint Bookmark / Restore**: Saves and restores an explicit board/notes/colors bookmark persisted in Room.
- **Killer Cage Combos Sheet** (`KILLER_9X9`): Shows valid unique-digit sum combinations for the selected cage, accounting for placed digits, with per-puzzle interactive strike-outs (reset automatically on new puzzle or restart).
- **Smart Coach**: Two-step progressive hints (nudge -> full explanation -> apply digit/elimination -> link to Guidebook).

## Small-Screen Phone Ergonomics

Tunable parameters are centralized in `BoardErgonomicsConfig` ([SudokuBoard.kt](file:///data/user/0/ai.antigem/files/home/ascentdooku/app/src/main/java/com/ascentdooku/sudoku/ui/components/SudokuBoard.kt)):

| Parameter | Default | Purpose |
|---|---|---|
| `boardHorizontalMargin` | `6.dp` | Maximizes board width on 360dp-class phones |
| `noteCellPadding` | `0.5.dp` | Minimizes dead whitespace inside 3×3 pencil-mark sub-grids |
| `digitRatio9x9` / `digitRatio6x6` | `0.58f` / `0.54f` | Cell-proportional main digit size (`BoxWithConstraints` + `fontScale.multiplier`) |
| `noteRatio9x9` / `noteRatio6x6` | `0.275f` / `0.23f` | Cell-proportional pencil-mark size (`FontWeight.Medium`, `includeFontPadding = false`) |

### Keypad Layouts (`KeypadLayout`)
- **`COMPACT_2_ROW` (Default)**: `1–5` / `6–9 + Erase` on 9×9 (`1–4` / `5–6 + Erase` with 2× Erase width on 6×6), `52.dp` key height, `6.dp` gaps. Moves Erase out of the primary toolbar into the keypad's bottom-right slot.
- **`SINGLE_ROW`**: Single horizontal row of all digits (`58.dp` height, `3.dp` gaps); Erase appears in the primary toolbar.
- **`NUMPAD_3X3`**: Classic 3-column calculator pad (`46.dp` height, `8.dp` gaps); Erase appears in the primary toolbar.
- `GameScreen` places a `Spacer(Modifier.weight(1f))` above the bottom controls to anchor toolbar and keypad in the lower thumb zone.

## Accessibility & Themes

- **Visual Direction & Typography (`Theme.kt`)**: Warm Editorial Paper style (`FontFamily.Serif` display/headline headers paired with `FontFamily.SansSerif` UI controls and `fontFeatureSettings = "tnum"` tabular numerals on timers, stats, and digits; explicit `EditorialShapes` radius scale `6/8/12/16/20.dp`).
- **Themes (`Theme.kt`)**: Paper & Ink (warm editorial light + dedicated warm charcoal/sage dark board), Midnight Slate (dark blue-slate), Sepia Notebook (warm parchment), and Material You (Android 12+ dynamic wallpaper palette with a matching dynamically derived board palette), paired with System / Light / Dark brightness modes. All 47 text/board color pairings are verified against WCAG AA (`>= 4.5:1`).
- **Non-Color Conflict Marker**: Conflicting user-placed cells render a bottom-right triangular corner notch in addition to conflict coloring so errors never rely on hue alone.
- **Reduced Motion**: `LocalReducedMotion` reads Android's `ANIMATOR_DURATION_SCALE` and disables board cell color transitions and tools-strip expansion animations when animations are turned off.
- **Touch Targets & Semantics**: Interactive controls (toolbar buttons `>= 48.dp`, Tools color swatches `44.dp`, Coach dismiss `44.dp`, Custom Puzzle mini-keys `44.dp`) meet mobile touch-target minimums; Settings switches use unified `Modifier.toggleable(role = Role.Switch)` rows.
- **Colorblind Markers**: Distinct geometric corner markers (`● ▲ ■ ◆ ★`) paired 1:1 with the 5 cell highlight swatches on both board cells and Tools palette buttons.
- **High-Contrast Grid Lines**: Increases stroke widths (`1.4.dp` thin / `3.0.dp` thick) and line contrast for bright-sunlight or low-vision readability.
- **Cross-Hatching**: Optional muted shading on cells seen by placed instances of the highlighted digit.
- **Zen Mode**: Hides timer, mistake counter, and Coach button for distraction-free play.

## Strategy Guidebook, Stats & Replay

- **Guidebook (`GuidebookCatalog`, `GuidebookScreen`)**: 9 illustrated lessons across 4 tiers:
  - *Fundamentals*: Naked Single (`naked_single`), Hidden Single (`hidden_single`)
  - *Intermediate*: Naked Pair (`naked_pair`), Hidden Pair (`hidden_pair`), Pointing Pairs & Box-Line Reduction (`pointing_pair`)
  - *Advanced*: X-Wing (`x_wing`), XY-Wing (`xy_wing`)
  - *Variants*: Diagonal X Intersections (`diagonal_mastery`), Killer Cage Math & Rule of 45 (`killer_math`)
  - Each guide includes a `MiniDiagram`, step-by-step spotting notes, and an interactive `PracticeDrill` (placement or candidate elimination) tracked in Room `drill_progress`.
- **Stats (`StatsScreen`)**: Total won, win rate, current/best win streaks, best/average solve times, per-difficulty breakdown with `★` flawless (0-mistake) counts, and an interactive Daily Archive.
- **Post-Game Solve Replay (`SolveReplayDialog`)**: Launched from `VictoryDialog` using `GameHistory.buildReplayFrames()`, providing Play/Pause, `1× / 2× / 4×` speed chips, and a frame scrubber slider over a read-only `SudokuBoard`.
