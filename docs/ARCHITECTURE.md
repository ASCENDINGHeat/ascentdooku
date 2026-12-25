# Architecture

AscentDooku follows a layered, unidirectional data-flow architecture with pure-Kotlin domain engines decoupled from Android framework APIs.

```mermaid
flowchart TD
    UI["Compose UI Screens\n(Home, Game, Guidebook, Stats, Settings)"]
    NAV["AppNavGraph\n(Navigation Compose)"]
    VM["GameViewModel\n(StateFlow, SavedStateHandle, Mutex)"]
    OPS["GameHistory & BoardMutationOps\n(Pure State Helpers)"]
    ENG["Domain Engine\n(BoardGeometry, Solver, Generator,\nLogicalCoachEngine, QoLHelpers)"]
    REPO["SudokuRepository\n(IO Dispatcher + Validation)"]
    PREFS["UserPreferencesRepository\n(DataStore: ascentdooku_prefs)"]
    ROOM["AppDatabase / SudokuDao\n(Room v2 SQLite)"]
    AUDIO["SoundEffectsPlayer\n(Cached PCM + Channel)"]

    NAV --> UI
    UI --> VM
    UI --> AUDIO
    VM --> OPS
    VM --> ENG
    VM --> REPO
    VM --> PREFS
    REPO --> ROOM
```

## Package Layout

| Package | Key Files | Responsibility |
|---|---|---|
| `com.ascentdooku.sudoku` | `MainActivity.kt` | Edge-to-edge activity host; instantiates `AppDatabase`, `SudokuRepository`, `UserPreferencesRepository`, and `AscentDookuTheme`. |
| `domain.model` | `SudokuModels.kt` | Pure data models: `SudokuVariant`, `Difficulty`, `KillerCage`, `SudokuPuzzle`, `CoachTechnique`, `CoachHint`. |
| `domain.engine` | `BoardGeometry.kt`, `SudokuSolver.kt`, `SudokuGenerator.kt`, `LogicalCoachEngine.kt`, `QoLHelpers.kt` | Pure Kotlin Sudoku rules, MRV solver, puzzle generator, 11-technique logical coach, import/export, challenge strings, and grader. |
| `domain.guidebook` | `GuidebookCatalog.kt` | Static curriculum of 9 strategy guides (`StrategyGuide`, `MiniDiagram`, `PracticeDrill`). |
| `data.local` | `AppDatabase.kt`, `Entities.kt`, `SudokuDao.kt` | Room v2 SQLite tables (`saved_games`, `game_records`, `drill_progress`) and DAO queries. |
| `data.preferences` | `UserPreferencesRepository.kt` | `UserPreferencesSource` interface, `BoolPref` enum (18 toggles), 4 enum settings, and DataStore persistence. |
| `data.repository` | `SudokuRepository.kt` | Off-main-thread encoding/decoding, corruption validation, save/resume, completion records, and drill progress. |
| `navigation` | `AppNavGraph.kt` | Top-level `Scaffold` + `NavigationBar` (`play`, `guidebook`, `stats`, `settings`) and full-screen `game` route. |
| `ui.components` | `SudokuBoard.kt` | Reusable board renderer (`BoardErgonomicsConfig`, `SudokuCell`, `NotesSubGrid`, Canvas grid/cages/overlays). |
| `ui.screens.game` | `GameViewModel.kt`, `GameHistory.kt`, `BoardMutationOps.kt`, `GameScreen.kt`, `GameTopBar.kt`, `GameControls.kt`, `GameDialogs.kt` | Active game state machine, undo/redo/replay history, pure board ops, and modular game UI. |
| `ui.screens.home` | `HomeScreen.kt`, `CustomPuzzleDialog.kt` | Daily card, Continue Playing slots, variant/difficulty launcher, and custom puzzle/challenge import dialog. |
| `ui.screens.guidebook` | `GuidebookScreen.kt` | Strategy library, mini-board diagrams, and interactive placement/elimination practice drills. |
| `ui.screens.stats` | `StatsScreen.kt` | Per-variant/difficulty metrics, win streaks, flawless badges, and clickable Daily calendar archive. |
| `ui.screens.settings` | `SettingsScreen.kt` | Theme selector, brightness/keypad/font-scale chips, and data-driven gameplay/ergonomics switches. |
| `ui.theme` | `Theme.kt` | Material 3 schemes and `LocalBoardColors` (`SudokuBoardColors`) for Paper & Ink, Midnight Slate, Sepia, and Material You. |
| `ui.audio` | `SoundEffectsPlayer.kt` | Zero-asset synthesized PCM tactile sound effects. |

## State & Concurrency Model (`GameViewModel`)

### State Streams
- `uiState: StateFlow<GameUiState>`: Board digits, notes, cell colors, conflicts, selection, active tool modes, mistakes, coach hint, status banner, and challenge target.
- `elapsedSeconds: StateFlow<Long>`: Kept separate from `GameUiState` so 1-second timer ticks recompose only `GameTimerText`, not `GameScreen`, `SudokuBoard`, `GamePrimaryToolbar`, or `GameNumberPad`.
- `prefs: StateFlow<UserPreferences>`: Collected from `UserPreferencesSource.preferences`.
- `soundEvents: SharedFlow<SoundEvent>`: Buffered (`extraBufferCapacity = 8`) one-shot audio cues consumed by `GameScreen`.

### Coroutine & Persistence Safety
- **Injectable dispatchers**: `GameViewModel` accepts `mainDispatcher` (`Dispatchers.Main.immediate`) and `computeDispatcher` (`Dispatchers.Default`), and `SudokuRepository` accepts `ioDispatcher` (`Dispatchers.IO`). Production uses the defaults; JVM unit tests inject `Dispatchers.Unconfined` with fake DAO/preferences sources.
- **Single active load job (`loadJob`)**: Starting, resuming, or loading a daily/custom game cancels any previous `loadJob` and passes `checkCancelled = { ensureActive() }` into `SudokuGenerator` so abandoned generations stop immediately instead of clobbering the active board.
- **Off-main-thread Coach hints (`hintJob`)**: `requestCoachHint()` runs `LogicalCoachEngine.findNextHint(...)` on `computeDispatcher` and verifies the puzzle ID and board snapshot are unchanged before applying the hint.
- **Serialized DB writes (`saveMutex`)**: All `saveGame`, `recordCompletion`, and `clearSavedGame` calls run under a single `Mutex`. `persistCurrentState()` reads the freshest `_uiState` and `_elapsedSeconds` inside the lock and skips writes if `activeSessionCompleted` is true, preventing out-of-order commits or post-win resurrection of saved slots.
- **Process-death recovery (`SavedStateHandle`)**: `GameViewModel.Factory` supplies `extras.createSavedStateHandle()`. Active `slotKey` values are saved under `ACTIVE_SLOT_KEY`, auto-resumed in `init`, and backed by `ensurePuzzleLoaded()` in `GameScreen` so process death never traps the user on a loading spinner.
- **Lifecycle pause & persist**: `GameScreen` attaches a `LifecycleEventObserver` on `LocalLifecycleOwner` to call `viewModel.onAppBackgrounded()` on `Lifecycle.Event.ON_STOP`, pausing the timer and persisting elapsed time.

### Mistake Limit & "Continue Unlimited" Accounting
- Reaching `maxMistakes` (3) pauses the timer and shows `GameOverDialog` without immediately inserting a loss record.
- Choosing **Continue Unlimited** clears `isGameOver`, sets `unlimitedMistakesOverride = true`, and saves the board. Resuming a saved game with `mistakes >= 3` automatically restores `unlimitedMistakesOverride = true`.
- Choosing **Restart** or leaving a Game Over board calls `finalizePendingLossIfAny()`, recording a single `GameRecordEntity(isWon = false)` and clearing the saved slot.

## Navigation Contracts (`AppNavGraph`)
- Top-level tabs: `play`, `guidebook`, `stats`, `settings`.
- Full-screen game route: `game`, launched with `launchSingleTop = true`.
- Guidebook deep-linking from Coach hints uses `pendingGuideId` with an `onConsumeInitialGuide` callback so returning to the Guidebook tab later does not reopen an old strategy guide; `runningDrill` is keyed on `activeGuide?.id`.
- All Room/ViewModel flows in `AppNavGraph` and `GameScreen` use `collectAsStateWithLifecycle`.

## Compose Rendering & Audio Performance
- **`SudokuBoard.kt`**:
  - Extracts a skippable `SudokuCell` composable per cell so tapping or editing one cell avoids recomposing unchanged cells.
  - Hoists `CageDashPathEffect` (`PathEffect.dashPathEffect`) to file scope to eliminate per-frame allocations inside `Canvas`.
  - Gates `board.contentHashCode()` on active cross-hatching or non-empty Killer cages.
- **`GameControls.kt`**:
  - `GamePrimaryToolbar` and `GameNumberPad` accept narrowed primitives instead of whole `GameUiState`.
  - Remaining digit counts are computed once per board change via `remember(board, gridSize)`.
- **`SoundEffectsPlayer.kt`**:
  - Synthesizes 22.05 kHz 16-bit mono PCM waveforms (`PLACE`, `NOTE`, `MISTAKE`, `HOUSE_COMPLETE`, `PUZZLE_COMPLETE`) lazily once into a `ConcurrentHashMap`.
  - Consumes events sequentially from a bounded `Channel(capacity = 4, DROP_OLDEST)` using cancellable `delay()` instead of `Thread.sleep()`, preventing concurrent `AudioTrack` exhaustion.
  - Released via `DisposableEffect(soundPlayer)` in `GameScreen`.
