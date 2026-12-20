# AscentDooku — LoC Optimization & Modularization Draft

**Date:** 2026-12-20  
**Baseline Commit:** `b72fe8d`  
**Current Codebase Size:** `7,863` Kotlin LoC across `27` files (`7,566` main + `297` test)  
**Target Codebase Size:** `~6,100–6,200` Kotlin LoC (**~21–23% reduction**, `-1,650 to -1,750 LoC`)  
**Max File Size Target:** `≤ 450` LoC per file (eliminating both 1,000-line monoliths)  
**Feature Parity:** **100%** (zero features removed; zero DataStore key renames; zero Room schema changes)

---

## Guardrails & Style Principles

1. **Clean & Idiomatic, No Code-Golfing**: Reduce lines through genuine deduplication, unified state-mutation pipelines, data-driven Compose lists, and shared UI primitives — never by cramming unreadable one-liners or stripping useful domain KDoc.
2. **Zero Regressions**: Preserve all existing DataStore keys (`ascentdooku_prefs`), Room schema (`version = 2`), navigation routes, and all 17 unit tests.
3. **Incremental Verification**: Run `adev './gradlew testDebugUnitTest --console=plain'` after each tier to verify 0 warnings and 100% green tests before moving to the next tier.

---

## Baseline Hotspots (Current Top 16 Files)

| File | Current LoC | Target LoC | Est. Delta | Strategy |
|---|---:|---:|---:|---|
| `GameViewModel.kt` | 1,073 | ~630 (split 3 files) | -443 | Unify board mutations + extract undo/checkpoint & board-ops helpers |
| `GameScreen.kt` | 988 | ~840 (split 4 files) | -148 | Split top bar, controls/keypad, dialogs/sheets; deduplicate keypad button wiring |
| `GuidebookScreen.kt` | 553 | ~365 | -188 | Deduplicate drill board/status cards & compact dialog/filter layout |
| `LogicalCoachEngine.kt` | 458 | ~335 | -123 | Share house/subset iteration helpers across Hidden/Naked Singles, Pairs & Claiming |
| `HomeScreen.kt` | 456 | ~330 | -126 | Extract reusable `VariantCard` / `SectionHeader` & data-driven difficulty chips |
| `GuidebookCatalog.kt` | 446 | 446 | 0 | Static curriculum data — leave intact for clarity |
| `SudokuBoard.kt` | 438 | ~360 | -78 | Deduplicate tap/drag coordinate math & Killer cage border edge loop |
| `CustomPuzzleDialog.kt` | 313 | ~230 | -83 | Merge repeated digit-picker & validation feedback blocks |
| `QoLHelpers.kt` | 291 | ~225 | -66 | Reuse `BoardGeometry` house lists & simplify cage combination recursion |
| `SettingsScreen.kt` | 289 | ~165 | -124 | Replace 15 copy-pasted `QoLToggleRow(...)` blocks with a data-driven list + generic `EnumChipRow` |
| `StatsScreen.kt` | 288 | ~210 | -78 | Extract `StatMetricCard` & fold repeated variant/difficulty aggregation |
| `BoardGeometry.kt` | 272 | ~220 | -52 | Consolidate row/col/box/diagonal unit builders |
| `Theme.kt` | 223 | ~170 | -53 | Deduplicate light/dark `BoardColors` & `ColorScheme` builders |
| `SudokuRepository.kt` | 222 | ~165 | -57 | Unify `encodeMap`/`decodeMap` helpers for notes & cellColors |
| `AppNavGraph.kt` | 179 | ~130 | -49 | Pass a single `SettingsCallbacks` / `prefsRepo` action lambda & helper `launchGame {}` |
| `UserPreferencesRepository.kt` | 154 | ~95 | -59 | Replace `Keys` + `when(keyName)` string map with typed `BoolPref` enum |

**Projected Total Reduction:** `~1,725 LoC` (`7,863 → ~6,138 LoC`, **-21.9%**).

---

## Tier 1 — High-Impact Core (`~775 LoC` saved, eliminates both 1,000-LoC monoliths)

### 1.1 `GameViewModel.kt` (`1,073 → ~380 LoC` + 2 focused helpers `~250 LoC`)
- **Current duplication**:
  - Peer-note auto-removal loop is duplicated in `inputDigit()`, `fillNakedSingles()`, and `applyCoachHint()`.
  - Undo push + `conflicts` recompute + `completedHouseKeys` check + sound emit + `recordCompletion()` / `persistCurrentState()` is repeated 6+ times across `inputDigit`, `eraseTargets`, `applyCellColor`, `fillNakedSingles`, `autoFillCandidates`, `restoreCheckpoint`, and `applyCoachHint`.
  - Game launch/reset (`startNewGame`, `startCustomGame`, `startDailyGame`, `resumeGame`, `restartCurrentPuzzle`) repeats timer reset, house-key init, and persistence.
- **Optimization blueprint**:
  - Extract **`GameHistory.kt`** (`~110 LoC`): encapsulates `BoardSnapshotEntry`, `undoStack`, `redoStack`, `savedCheckpoint`, `push()`, `undo()`, `redo()`, `canUndo`, `canRedo`, `clear()`.
  - Extract **`BoardMutationOps.kt`** (`~140 LoC`, pure functions — easily unit-testable): `stripPeerNote(notes, cell, digit, variant, cages)`, `applySinglePlacement(...)`, `applyNakedSingles(...)`, `toggleNotes(...)`, `eraseCells(...)`.
  - Add a single **`commitMutation(...)`** helper inside `GameViewModel` that handles `history.push`, conflict recomputation, house-completion pulse, sound emission, win/game-over recording, and `persistCurrentState()` in one place.
  - Unify game startup via a single `activatePuzzle(puzzle, board, notes, cellColors, checkpoint, elapsed, mistakes, hintsUsed, banner)` helper.

### 1.2 `GameScreen.kt` (`988 → ~340 LoC` + 3 focused UI files `~500 LoC`)
- **Current duplication**:
  - `Single Row` and `3×3 Numpad` instantiate nearly identical `DigitKeyButton` call sites with duplicate haptic/tap/long-press lambdas.
  - All dialogs (Victory, Game Over, Killer Cage Combos Bottom Sheet), TopAppBar + overflow menu, Tools Strip, and SmartCoachCard live in one 988-line file.
- **Optimization blueprint**:
  - **`GameScreen.kt`** (`~340 LoC`): top-level `Scaffold`, lifecycle effects (`FLAG_KEEP_SCREEN_ON`, `soundEvents`), and layout composition.
  - **`GameTopBar.kt`** (`~140 LoC`): `TopAppBar` + Zen/Pause/Overflow menu.
  - **`GameControls.kt`** (`~220 LoC`): Primary `ToolbarButton` row, collapsible `ToolsStrip`, unified `NumberPad` (shared `DigitKeyButton` factory for Single Row & 3×3 Numpad), and helper caption.
  - **`GameDialogs.kt`** (`~140 LoC`): `SmartCoachCard`, `KillerCombosSheet`, `VictoryDialog`, `GameOverDialog`.

### 1.3 `UserPreferencesRepository.kt` (`154 → ~95 LoC`) & `SettingsScreen.kt` (`289 → ~165 LoC`)
- **Current duplication**:
  - 15 boolean keys declared in `Keys`, read individually in `preferences`, and mapped again in a 16-branch `when (keyName)` string table.
  - `SettingsScreen.kt` repeats 15 verbose `QoLToggleRow(...)` blocks and 3 near-identical `FilterChip` rows (`DarkModePreference`, `KeypadLayout`, `BoardFontScale`).
- **Optimization blueprint**:
  - Introduce a typed `enum class BoolPref(val keyName: String, val defaultValue: Boolean)` (preserving exact DataStore key names!) with `val prefKey = booleanPreferencesKey(keyName)`.
  - In `SettingsScreen.kt`, extract a generic `EnumChipSelector<T>` (`~18 LoC`) and render the 15 toggles from a compact `listOf(ToggleSpec(...))` data table (`~55 LoC` instead of `~140 LoC`).

---

## Tier 2 — Secondary Screens, Board & Navigation (`~600 LoC` saved)

### 2.1 `GuidebookScreen.kt` (`553 → ~365 LoC`)
- Consolidate the interactive drill board wrapper, feedback banner, and step cards into compact sub-composables; eliminate repeated `Card`/`Row` styling boilerplate.

### 2.2 `HomeScreen.kt` (`456 → ~330 LoC`) & `CustomPuzzleDialog.kt` (`313 → ~230 LoC`)
- Extract a shared `SectionTitle` + `VariantSelectorCard` in `HomeScreen.kt`.
- In `CustomPuzzleDialog.kt`, share the digit-pad input and unify the Paste/Grid validation banner flow.

### 2.3 `StatsScreen.kt` (`288 → ~210 LoC`) & `AppNavGraph.kt` (`179 → ~130 LoC`)
- In `StatsScreen.kt`, extract a single `MetricTile` composable and compute summary stats in one pass over `records`.
- In `AppNavGraph.kt`, add a local `fun launchGame(action: () -> Unit)` helper to remove 5 repeated `gameViewModel.startX(); navController.navigate("game")` blocks, and pass a single `onUpdatePref` / `prefsRepo` handler to `SettingsScreen`.

### 2.4 `SudokuBoard.kt` (`438 → ~360 LoC`)
- Extract a single `offsetToCell(offset, size, n): Int` helper (currently duplicated 3× across tap, drag-start, and drag-move).
- Simplify the 4-direction Killer cage border drawing loop (`top`/`bottom`/`left`/`right`) with a small helper lambda instead of 4 repeated 12-line `drawLine` blocks.

---

## Tier 3 — Domain Engine, Data & Theme (`~350 LoC` saved)

### 3.1 `LogicalCoachEngine.kt` (`458 → ~335 LoC`)
- Extract shared unit-scanning helpers (`forEachHouse`, `findNakedSubset`, `findLockedCandidates`) to remove repeated row/col/box iteration boilerplate while keeping identical hint ordering and explanations.

### 3.2 `QoLHelpers.kt` (`291 → ~225 LoC`) & `BoardGeometry.kt` (`272 → ~220 LoC`)
- Reuse `BoardGeometry.allHouses(variant)` inside `QoLHelpers.findCompletedHouses` instead of rebuilding row/col/box index lists.
- Streamline `BoardGeometry` unit/peer builders without changing cached performance.

### 3.3 `SudokuRepository.kt` (`222 → ~165 LoC`) & `Theme.kt` (`223 → ~170 LoC`)
- Unify semicolon-delimited `key:value` map parsing/serialization (`encodeMap`/`decodeMap`) shared by `notes` and `cellColors`.
- Deduplicate `BoardColors` / `ColorScheme` definitions in `Theme.kt` using a compact palette table.

---

## Phased Execution & Verification Plan

| Phase | Scope | Verification Gate |
|---|---|---|
| **Phase 1 (Tier 1)** | `GameViewModel` split + `GameScreen` split + `UserPreferencesRepository` & `SettingsScreen` | `adev './gradlew testDebugUnitTest --console=plain'` (0 warnings, all tests pass) |
| **Phase 2 (Tier 2)** | `GuidebookScreen`, `HomeScreen`, `CustomPuzzleDialog`, `StatsScreen`, `AppNavGraph`, `SudokuBoard` | `adev './gradlew testDebugUnitTest --console=plain'` (0 warnings, all tests pass) |
| **Phase 3 (Tier 3)** | `LogicalCoachEngine`, `QoLHelpers`, `BoardGeometry`, `SudokuRepository`, `Theme` + new unit tests for `GameHistory` & `BoardMutationOps` | Full `testDebugUnitTest` + LoC audit (`wc -l`) + optional push to GitHub Actions CI |

---

## Ready for Review

Reply with:
- **Approve all phases** (I'll execute Phase 1 → 2 → 3 with test verification after each),
- **Start with Phase 1 only** (highest ROI: splits both 1,000-line files & cuts ~775 LoC), or
- **Any adjustments** you'd like to make to the targets or file splits.
