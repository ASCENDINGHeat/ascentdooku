# AscentDooku Documentation

AscentDooku (`com.ascentdooku.sudoku`) is an offline-first native Android Sudoku app built with Kotlin and Jetpack Compose.

## Tech Stack & Targets

| Property | Value |
|---|---|
| Language / UI | Kotlin 2.1.10, Jetpack Compose (BOM `2025.04.00`), Material 3 |
| Android SDK | `minSdk 26`, `targetSdk 35`, `compileSdk 35`, Java 17 bytecode |
| Persistence | Room `2.7.0` (`version = 2`, KSP schema export) + DataStore Preferences `1.1.4` |
| Navigation | Navigation Compose `2.8.9`, Lifecycle `2.8.7` (`SavedStateHandle`, `collectAsStateWithLifecycle`) |
| Permissions | None (100% offline, `android:allowBackup="false"`) |
| License | MIT ([LICENSE](../LICENSE)) |

## Documentation Map

| Document | Scope |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Package layout, `GameViewModel` state/concurrency model, navigation, Compose performance, synthesized audio |
| [SUDOKU_ENGINE.md](SUDOKU_ENGINE.md) | Variants, `BoardGeometry`, `SudokuSolver`, `SudokuGenerator`, `LogicalCoachEngine`, and `QoLHelpers` protocols |
| [DATA_AND_PERSISTENCE.md](DATA_AND_PERSISTENCE.md) | Room v2 schema & migrations, `SudokuRepository` serialization/validation, DataStore `ascentdooku_prefs` keys |
| [UX_AND_ERGONOMICS.md](UX_AND_ERGONOMICS.md) | Input workflows, `BoardErgonomicsConfig`, keypad layouts, themes, accessibility, Guidebook, Stats, Replay |
| [BUILD_TEST_CI.md](BUILD_TEST_CI.md) | Local builds, JVM unit test suite (33 tests), GitHub Actions CI, and contributor/hygiene rules |

### Historical Design Drafts

- [LOC_OPTIMIZATION_DRAFT.md](LOC_OPTIMIZATION_DRAFT.md): Modularization plan executed in commit `8f793dc` (split `GameViewModel` and `GameScreen`, unified `BoolPref` and UI primitives).
- [POST_LOC_FEATURE_DRAFT.md](POST_LOC_FEATURE_DRAFT.md): Phase 1 zero-cost features and phone ergonomics plan executed in commit `0a54988`, plus the deferred Phase 2 `LeaderboardPort` blueprint.

## Key Invariants

1. **Offline-first**: Zero network calls, zero analytics, and zero Android permissions.
2. **Schema stability**: Keep Room `@Database(version = 2)` entities and DataStore `"ascentdooku_prefs"` key names backward-compatible. Add explicit Room `Migration` objects for any future version bump (`2 -> 3+`).
3. **Unique-solution guarantee**: Generated puzzles and verified custom puzzles must pass `SudokuSolver.countSolutions(..., limit = 2) == 1` without step-limit truncation (`SEARCH_TRUNCATED = -1`).
4. **Zero-warning builds**: `testDebugUnitTest` must pass with 0 Kotlin compiler warnings and 0 failing tests.
