# AscentDooku — Post-LoC Zero-Upfront-Cost Feature Draft

**Date:** 2026-12-20  
**Prerequisite:** Complete [LOC_OPTIMIZATION_DRAFT.md](LOC_OPTIMIZATION_DRAFT.md) first so these features plug directly into `GameHistory`, `BoardMutationOps`, `GameControls`, `GameDialogs`, and `BoolPref`.  
**Upfront Cost (Phase 1):** **\$0**, **0 new Gradle dependencies**, **0 Room DB migrations**, **0 new Android permissions** (100% offline).

---

## Net LoC Budget

| Milestone | Est. Total LoC | Net vs. Today (`7,863`) |
|---|---:|---:|
| Current Baseline (`b72fe8d`) | 7,863 | — |
| After LoC Optimization (Tiers 1–3) | ~6,138 | **-1,725 (-21.9%)** |
| After Phase 1 Zero-Cost Features (Pillars A–E) | ~6,523 | **-1,340 (-17.0%)** |

Every file remains **≤ 450 LoC** even after adding all 13 features.

---

## Phase 1 — Zero-Upfront-Cost Features (`~385 LoC` total)

### Pillar A: Solving UX & Visual Aids (`~95 LoC`)
1. **Cross-Hatching ("Seen Cells" Shading)** (`~25 LoC`)
   - **Behavior**: When a digit `d` is active/highlighted, cells that are *seen* by any already-placed `d` (same row, column, box, or diagonal) receive a subtle muted tint so open valid spots pop out immediately.
   - **Setting**: `BoolPref.CROSS_HATCHING` (`"cross_hatching"`, default **`false`** — opt-in in Settings).
   - **Reuses**: `BoardGeometry.peersOf(...)` + `SudokuBoard` cell background layer.
2. **Check Board (Sanity Flash)** (`~25 LoC`)
   - **Behavior**: Action in Tools strip / overflow menu that temporarily highlights (2.5s pulse or until next edit) any user-placed digits that don't match `puzzle.solution`, without revealing the correct answers or counting as a Coach hint.
   - **Reuses**: `GameUiState.pulsingCells` (or a dedicated `checkedWrongCells: Set<Int>`) + `SudokuBoard` conflict tint.
3. **Backtrack to Last Safe State** (`~25 LoC`)
   - **Behavior**: Action in Tools strip / overflow menu that scans `GameHistory.undoStack` backwards to find the most recent board snapshot with zero wrong placements (`board[i] == 0 || board[i] == solution[i]`) and restores it as a single undoable step.
   - **Reuses**: `GameHistory` snapshots + `GameViewModel.commitMutation(...)`.
4. **Quick Clear All Notes / Clear All Colors** (`~20 LoC`)
   - **Behavior**: Compact pills in the collapsible `ToolsStrip` to wipe all pencil marks or all cell highlight colors in one undoable step.
   - **Reuses**: `GameViewModel.commitMutation(...)`.

### Pillar B: Competitive & Social Zero-Backend (`~80 LoC`)
5. **"Challenge a Friend" Share & Ghost Target** (`~45 LoC`)
   - **Behavior**:
     - On `VictoryDialog`, alongside "Share Spoiler-Free Result", add **"Challenge a Friend"** which shares a compact text block containing the variant, 81/36-char givens string, and your time/mistakes (e.g., `ASCENT|CLASSIC_9X9|<givens>|245|0`).
     - `CustomPuzzleDialog` auto-detects this format on paste, loads the puzzle with a subtle banner (`"Challenge target: 04:05 (0 mistakes)"`), and compares your finish time against the friend's target on `VictoryDialog`.
   - **Reuses**: `QoLHelpers.parseBoardString` / `exportBoardString` + `CustomPuzzleDialog`.
6. **Local Personal Bests, Win Streaks & Flawless Badges** (`~35 LoC`)
   - **Behavior**: Computes per-difficulty Personal Best time, current/longest win streak, and flawless (0-mistake) count directly from existing `GameRecordEntity` rows in `StatsScreen`.
   - **Reuses**: Existing `SudokuRepository.observeAllRecords()` — zero DB changes.

### Pillar C: Replay & Analysis (`~105 LoC`)
7. **Post-Game Solve Replay** (`~65 LoC`)
   - **Behavior**: "Watch Replay" button on `VictoryDialog` opens an overlay/sheet showing `SudokuBoard` stepping through the session's `GameHistory` snapshots from initial givens to final solution, with Play/Pause, 1× / 2× / 4× speed toggle, and a scrubber slider.
   - **Reuses**: `GameHistory` snapshots + `SudokuBoard` (read-only mode).
8. **Custom Puzzle Difficulty & Technique Grader** (`~40 LoC`)
   - **Behavior**: When `CustomPuzzleDialog` verifies a unique solution, it runs a fast `LogicalCoachEngine` simulation loop on `Dispatchers.Default` to display the estimated difficulty tier and the hardest technique required (e.g., *"Verified Unique • Est. Hard (Pointing Pair, Naked Pair)"*).
   - **Reuses**: `LogicalCoachEngine.findNextHint(...)` + `QoLHelpers.validateCustomPuzzle(...)`.

### Pillar D: Accessibility & Ergonomics (`~40 LoC`)
9. **Colorblind-Friendly Cell Swatch Markers** (`~25 LoC`)
   - **Behavior**: When enabled, renders a crisp, subtle corner symbol (`● ▲ ■ ◆ ★`) matching each of the 5 `CellHighlightPalette` colors on both the board cells and the Tools palette swatches.
   - **Setting**: `BoolPref.COLORBLIND_MARKERS` (`"colorblind_markers"`, default `false`).
10. **High-Contrast Grid Lines** (`~15 LoC`)
    - **Behavior**: Increases inner/outer grid line opacity and stroke thickness in `SudokuBoard` for low-vision or bright-sunlight readability.
    - **Setting**: `BoolPref.HIGH_CONTRAST_GRID` (`"high_contrast_grid"`, default `false`).

### Pillar E: Small-Screen Phone Ergonomics (`~65 LoC`, adjustable parameters)
11. **Edge-to-Edge Board & Dynamic Cell-Proportional Typography** (`~25 LoC`)
    - Reduce board side margins from `16.dp` → **`6.dp`** (reclaiming `20.dp` of board width, ~+15% cell area on 360dp phones).
    - Replace hardcoded `8.sp` notes / `20.sp` digits with `BoxWithConstraints` cell-proportional sizing (`cellSizeDp * noteRatio * fontScale` ≈ `11.sp` notes with `FontWeight.Medium`, `0.5.dp` inset, and `PlatformTextStyle(includeFontPadding = false)`; `cellSizeDp * digitRatio * fontScale` ≈ `24.sp` digits).
    - Centralize ratios & padding in a tunable `BoardErgonomicsConfig` object alongside the existing `BoardFontScale` setting (`Compact` / `Standard` / `Large`).
12. **2-Row Compact Keypad (`1–5` / `6–9 + Erase`) as Default** (`~25 LoC`)
    - Add `KeypadLayout.COMPACT_2_ROW` as the new default (`~64dp × 52dp` thumb targets on 360dp phones; `1–3` / `4–6 + Erase` on Mini 6×6).
    - Keep **Single Row** (widened via `6.dp` margins + `3.dp` gaps + `58.dp` height) and **3×3 Numpad** selectable in Settings.
    - When `COMPACT_2_ROW` is active, `Erase` lives in the keypad's bottom-right slot so the toolbar above stays spacious with 5 buttons.
13. **Thumb-Anchored Vertical Layout & Clean Toolbar** (`~15 LoC`)
    - Anchor board + toolbar + keypad cleanly toward the lower thumb zone (with configurable top/between-section spacing), remove the permanent bottom tip line (only show transient status/banners when active), and enforce single-line non-wrapping toolbar labels (`"Notes"` / `"Erase"` with active pill tint).
    - *Deferred*: Killer Sudoku cage-sum / note-`1` overlap offset (deferred until Killer variants are tested on-device).

---

## Phase 2 — Optional Online Leaderboard Blueprint (Deferred / Plug-In)

When ready to add online Daily / Difficulty leaderboards, keep core gameplay decoupled behind a single interface:

```kotlin
interface LeaderboardPort {
    val isAvailable: Boolean
    suspend fun submitScore(boardKey: String, elapsedMillis: Long, mistakes: Int)
    fun openLeaderboardUi(boardKey: String)
}
```

- **Default (Phase 1)**: `NoOpLeaderboardPort` — 100% offline, zero permissions.
- **Adapter Option A — Google Play Games Services v2** (`~75 LoC`):
  - **Pros**: Unlimited free usage, automatic Play Games profile sign-in, native Daily/Weekly/All-Time + Friends UI, Achievements & Cloud Saves included.
  - **Requirements**: \$25 one-time Google Play Console fee, SHA-1 OAuth linkage, Google Play Services on device.
- **Adapter Option B — Cloudflare Workers + D1** (`~60 LoC` Worker + `~90 LoC` Kotlin HTTPS client):
  - **Pros**: \$0/month (100K req/day, 5 GB SQLite), never pauses, works on de-Googled / sideloaded Android devices, no heavy SDK.
  - **Requirements**: Free Cloudflare account, `INTERNET` permission, anonymous nickname + daily-solution verification in Worker.

---

## Suggested Execution Order

1. **Step 1**: Execute [LOC_OPTIMIZATION_DRAFT.md](LOC_OPTIMIZATION_DRAFT.md) (Phases 1–3) → verify `testDebugUnitTest` + `wc -l`.
2. **Step 2**: Execute **Phase 1** of this draft (Pillars A–D) → verify `testDebugUnitTest` + push to GitHub Actions CI for a fresh APK.
3. **Step 3 (Optional)**: Plug in your preferred `LeaderboardPort` adapter whenever you decide between GPGS v2 or Cloudflare Workers + D1.
