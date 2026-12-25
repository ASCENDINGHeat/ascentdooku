# Data & Persistence

AscentDooku stores all user state locally on-device using Room (SQLite) and Jetpack DataStore Preferences.

## Room Database (`AppDatabase`)

- **Database file**: `ascentdooku.db`
- **Schema version**: `2` (`exportSchema = true`)
- **Exported schema baseline**: `app/schemas/com.ascentdooku.sudoku.data.local.AppDatabase/2.json` (configured via `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` in `app/build.gradle.kts`).
- **Migration policy**: `.fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)` permits clean upgrades from legacy v1 installs while preventing silent destructive wipes on future v2+ schema increments. Future schema changes (`version = 3+`) must provide explicit `Migration` objects.

### Tables (`Entities.kt`)

#### 1. `saved_games` (`SavedGameEntity`)
Stores one resumable puzzle per slot (`variant.name` for standard/custom games, or `DAILY_<YYYY-MM-DD>` for daily puzzles).

| Column | Type | Notes |
|---|---|---|
| `slotKey` | `TEXT` (PK) | e.g., `CLASSIC_9X9`, `MINI_6X6`, `DAILY_2026-12-20` |
| `puzzleId` | `TEXT` | Unique puzzle identifier |
| `variantName` / `difficultyName` | `TEXT` | Enum names parsed with `runCatching` |
| `givensCsv` / `solutionCsv` / `currentBoardCsv` | `TEXT` | Comma-separated `IntArray` |
| `notesEncoded` | `TEXT` | `cell:d1,d2;cell:d3` |
| `cagesEncoded` | `TEXT` | `id\|sum\|c1,c2,c3;...` |
| `dailyDate` | `TEXT?` | ISO date string or `null` |
| `elapsedSeconds` / `mistakes` / `hintsUsed` / `updatedAt` | `INTEGER` | Session counters & timestamp |
| `cellColorsEncoded` | `TEXT` | `cell:colorIdx;...` (default `""`) |
| `checkpointEncoded` | `TEXT` | `boardCsv#notesEncoded#colorsEncoded` (default `""`) |

#### 2. `game_records` (`GameRecordEntity`)
Append-only completion history powering `StatsScreen` (win rate, personal bests, averages, win streaks, flawless badges, and Daily archive).

| Column | Type | Notes |
|---|---|---|
| `id` | `INTEGER` (PK, auto-gen) | Record ID |
| `variantName` / `difficultyName` | `TEXT` | Enum names |
| `elapsedSeconds` / `mistakes` / `hintsUsed` | `INTEGER` | Final metrics |
| `isWon` / `isDaily` | `INTEGER` (Boolean) | Outcome and Daily flag |
| `dailyDate` | `TEXT?` | ISO date for Daily puzzles |
| `completedAt` | `INTEGER` | Epoch millis |

#### 3. `drill_progress` (`DrillProgressEntity`)
Tracks completed Guidebook practice drills (`guideId` PK, `completedAt`, `attempts`).

## Repository Serialization & Corruption Guards (`SudokuRepository`)

All suspend operations (`loadSavedGame`, `saveGame`, `clearSavedGame`, `recordCompletion`, `markDrillCompleted`) execute inside `withContext(ioDispatcher)` (`Dispatchers.IO` by default).

`loadSavedGame(slotKey)` validates decoded SQLite data before returning a `SavedGameSnapshot`:
- Rejects unknown `SudokuVariant` or `Difficulty` names.
- Rejects rows where `givens`, `solution`, or `currentBoard` length differs from `variant.cellCount`.
- Rejects rows containing out-of-range digits (`givens`/`currentBoard` outside `0..gridSize`, or `solution` outside `1..gridSize`).
- For `KILLER_9X9`, rejects rows with empty cages or cage cell indices outside `0 until cellCount` (and `decodeCages` drops any cage with an empty cell list).
- Sanitizes `notes` and `cellColors` to valid cell indices and digit ranges.
- Drops a corrupted `checkpoint` (returning `checkpoint = null`) without failing the rest of the saved board.
- Clamps `elapsedSeconds`, `mistakes`, and `hintsUsed` to `>= 0`.

## User Preferences (`UserPreferencesRepository`)

- **DataStore name**: `"ascentdooku_prefs"`
- **Interface**: `UserPreferencesSource` (`preferences: Flow<UserPreferences>`, `updateBool(pref, value)`), allowing fake implementations in JVM tests.
- All enum reads fall back safely to defaults via `runCatching { enumValueOf<E>(it) }`.

### Enum Preferences (`StringKeys`)

| Key | Enum | Default | Options |
|---|---|---|---|
| `theme_style` | `AppThemeStyle` | `PAPER_INK` | `PAPER_INK`, `MIDNIGHT_SLATE`, `SEPIA`, `DYNAMIC_YOU` |
| `dark_mode` | `DarkModePreference` | `SYSTEM` | `SYSTEM`, `LIGHT`, `DARK` |
| `keypad_layout` | `KeypadLayout` | `COMPACT_2_ROW` | `COMPACT_2_ROW`, `SINGLE_ROW`, `NUMPAD_3X3` |
| `board_font_scale` | `BoardFontScale` | `STANDARD` | `COMPACT` (0.88×), `STANDARD` (1.0×), `LARGE` (1.16×) |

### Boolean Preferences (`BoolPref`)

| Key | Enum Entry | Default | Purpose |
|---|---|---|---|
| `mistake_limit` | `MISTAKE_LIMIT` | `true` | 3-mistake Game Over trigger (with Continue Unlimited option) |
| `live_conflict` | `LIVE_CONFLICT` | `true` | Immediate peer/cage conflict highlighting |
| `peer_highlight` | `PEER_HIGHLIGHT` | `true` | Shade active cell's row, column, box, diagonal, and cage |
| `same_digit_highlight` | `SAME_DIGIT_HIGHLIGHT` | `true` | Highlight matching placed digits across the board |
| `candidate_filter` | `CANDIDATE_FILTER` | `true` | Highlight matching pencil-mark candidates for active digit |
| `auto_remove_notes` | `AUTO_REMOVE_NOTES` | `true` | Strip placed digit from peer cells' pencil marks |
| `show_remaining` | `SHOW_REMAINING` | `true` | Show remaining count badge under each keypad digit |
| `hide_completed` | `HIDE_COMPLETED` | `true` | Fade/disable keypad digit once all instances are placed |
| `show_timer` | `SHOW_TIMER` | `true` | Display elapsed timer in game header |
| `haptics` | `HAPTICS` | `true` | Tactile haptic feedback on board and keypad |
| `sound_effects` | `SOUND_EFFECTS` | `false` | Synthesized PCM sound effects |
| `zen_mode` | `ZEN_MODE` | `false` | Hide timer, mistake counter, and Coach button |
| `keep_screen_awake` | `KEEP_SCREEN_AWAKE` | `true` | Set `FLAG_KEEP_SCREEN_ON` while `GameScreen` is visible |
| `digit_first` | `DIGIT_FIRST` | `true` | Tap digit to lock/highlight, then tap cells to fill |
| `killer_remaining` | `KILLER_REMAINING` | `true` | Display remaining cage sum next to target sum |
| `cross_hatching` | `CROSS_HATCHING` | `false` | Shade cells seen by placed instances of active digit |
| `colorblind_markers` | `COLORBLIND_MARKERS` | `false` | Render geometric symbols (`● ▲ ■ ◆ ★`) on colored cells/swatches |
| `high_contrast_grid` | `HIGH_CONTRAST_GRID` | `false` | Thicker, higher-contrast grid lines |

## Privacy & Backup Posture
- `AndroidManifest.xml` declares zero `<uses-permission>` entries and sets `android:allowBackup="false"` to protect local database integrity and prevent unintended cloud/ADB backup leakage.
- Share actions (`GameTopBar.shareText`) use `Intent.createChooser` with `ACTION_SEND` (`text/plain`), falling back to clipboard copy if no handler is available.
