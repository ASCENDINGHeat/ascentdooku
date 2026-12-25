# Build, Testing & CI

## Local Build & Verification

### Standard Desktop / Linux / macOS
```bash
./gradlew testDebugUnitTest --console=plain
./gradlew assembleDebug --console=plain
```

### Android Termux / AntiGem Environment
In the AntiGem Android environment, OpenJDK 21 and Android SDK (`/root/android-sdk`) live inside the `proot-distro` Ubuntu container wrapped by the `adev` helper:
```bash
adev './gradlew testDebugUnitTest --console=plain'
```
- Use `$TMPDIR` for redirected logs (never `/tmp`).
- Use `GIT_CONFIG_NOSYSTEM=1` when running `git` and `GODEBUG=netdns=cgo` when running `gh`.

## GitHub Actions CI

Workflow: [.github/workflows/android-ci.yml](../.github/workflows/android-ci.yml)
- **Triggers**: `push` on `main`/`master`, `pull_request`, and `workflow_dispatch`.
- **Environment**: `ubuntu-latest`, Temurin JDK 17, Gradle `8.11.1`.
- **Command**: `gradle testDebugUnitTest assembleDebug`.
- **Artifact**: Uploads `app/build/outputs/apk/debug/*.apk` as `ascentdooku-debug-apk`.

## Unit Test Suite (`app/src/test/java/com/ascentdooku/sudoku/`)

All 33 tests run on the pure JVM with JUnit 4 (no emulator or Robolectric required, zero extra test dependencies):

| Test File | Coverage |
|---|---|
| `SudokuEngineTest.kt` | Unique generation for Classic 9×9, Diagonal 9×9, Killer 9×9 (partitioned cages), Mini 6×6, deterministic Daily puzzle, all 11 `LogicalCoachEngine` techniques, Killer cage non-house Hidden Single regression, `SudokuSolver.SEARCH_TRUNCATED` sentinel, and repository codec round-trips. |
| `QoLHelpersTest.kt` | Board string export/import (digits, dots, whitespace, rejection of invalid lengths/digits/oversized strings), custom puzzle validation (conflicts, uniqueness, variant clue minimums), Killer cage combinations, completed houses across Mini/Diagonal/Killer, hardened Challenge-a-Friend parser bounds, spoiler-free share card, and cell-color/checkpoint codecs. |
| `GameHistoryAndOpsTest.kt` | `GameHistory` push/undo/redo/max-cap eviction, `findLastSafeState`, `buildReplayFrames`, `BoardMutationOps` (`placeDigit` peer-note stripping, `eraseCells` given protection, `toggleNotesBatch`, `toggleCellColor`, `fillNakedSingles`, `applyCandidateEliminations`), Challenge round-trip, and custom puzzle grader. |
| `GuidebookCatalogTest.kt` | Validates all 9 guides have unique IDs, well-formed `MiniDiagram` dimensions and `PracticeDrill` bounds, and confirms every non-null `CoachTechnique.guideId` resolves in `GuidebookCatalog.byId`. |
| `RepositoryAndViewModelTest.kt` | Uses in-memory `FakeSudokuDao`, `FakePreferencesSource`, `SavedStateHandle`, and `Dispatchers.Unconfined` to verify `SudokuRepository.loadSavedGame` corruption guards, Digit-First vs. Cell-First input, hybrid erase, checkpoints, backtrack-to-safe, `fillNakedSingles` misplaced-digit guard, `restartCurrentPuzzle` challenge target preservation, Continue Unlimited single-record stats & resume override, `SavedStateHandle` process-death auto-resume, `onAppBackgrounded` pause, and paused `applyCoachHint` guard. |

### Testing Conventions
- When instantiating `GameViewModel` in JVM tests, pass `Dispatchers.Unconfined` for `mainDispatcher`/`computeDispatcher` and always call `vm.clearForTest()` in a `finally` block so the timer coroutine scope cancels cleanly.
- Every new engine rule, parser, or `GameViewModel` state transition must include a unit test and compile with **0 Kotlin warnings**.

## Maintenance & Hygiene Rules
1. **Room Schema**: Keep `app/schemas/com.ascentdooku.sudoku.data.local.AppDatabase/2.json` committed. Any entity change requires incrementing `@Database(version = ...)` and adding a tested `Migration`.
2. **DataStore Keys**: Never rename existing keys in `BoolPref` or `StringKeys` without a migration path.
3. **Comment Hygiene**: Keep comments concise (1 line explaining *why*, constraints, or non-obvious invariants). Avoid decorative banners, numbered step narration, changelog comments, or comments that restate the code.
