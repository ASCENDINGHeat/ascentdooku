# Sudoku Engine & Algorithms

All Sudoku logic lives in pure Kotlin under `com.ascentdooku.sudoku.domain.engine` with zero Android dependencies.

## Supported Variants (`SudokuVariant`)

| Variant | Grid | Box Size | Extra Constraints | Supported Difficulties |
|---|---|---|---|---|
| `CLASSIC_9X9` | 9×9 (81 cells) | 3×3 | Rows, columns, boxes | Easy, Medium, Hard, Expert, Master |
| `DIAGONAL_9X9` | 9×9 (81 cells) | 3×3 | Both main diagonals contain 1–9 | Easy, Medium, Hard, Expert, Master |
| `KILLER_9X9` | 9×9 (81 cells) | 3×3 | Partitioned cages with unique digits matching target sums | Easy, Medium, Hard, Expert, Master |
| `MINI_6X6` | 6×6 (36 cells) | 2×3 | Fast 6×6 grid with asymmetric 2×3 boxes | Easy, Medium, Hard |

### Target Clue Counts (`Difficulty.targetClues`)

| Difficulty | Classic 9×9 | Diagonal X | Killer 9×9 | Mini 6×6 |
|---|---:|---:|---:|---:|
| Easy | 40 | 36 | 16 | 16 |
| Medium | 33 | 30 | 10 | 12 |
| Hard | 28 | 25 | 5 | 9 |
| Expert | 24 | 22 | 2 | 9 |
| Master | 21 | 20 | 0 | 9 |

## Board Geometry (`BoardGeometry`)
- **Indexing**: Flat 0-based `IntArray` (`index = row * gridSize + col`, human labels `R1C1`..`R9C9`).
- **Units (`allUnits`)**: Returns all full houses (rows, columns, boxes, plus main/anti-diagonals for `DIAGONAL_9X9`). Killer cages are only appended when `includeCages = true`, because cages hold 2–5 cells rather than all digits `1..9`.
- **Peers (`peersOf`)**: Union of row, column, box, applicable diagonal(s), and Killer cage cells (excluding the cell itself).
- **Validation (`isPlacementValid`)**: Checks row/column/box/diagonal uniqueness, plus Killer cage uniqueness, exact sum on the final cell, and achievable `minSum..maxSum` bounds for remaining empty cage cells.
- **Helpers**: `candidatesForCell`, `computeAllCandidates`, `findConflicts`, and `isBoardSolved`.

## Backtracking Solver (`SudokuSolver`)
- Uses **Minimum Remaining Values (MRV)** cell selection with bitmask candidate computation (`bits 1..n`) and Killer cage sum pruning.
- **`solve(board, variant, cages, random, maxSteps = 250_000)`**: Finds one solution (optionally shuffled for generation) and aborts safely if `maxSteps` is exceeded.
- **`countSolutions(board, variant, cages, limit = 2, maxSteps = 120_000)`**:
  - Counts solutions up to `limit` to verify uniqueness.
  - Returns `SudokuSolver.SEARCH_TRUNCATED` (`-1`) if `maxSteps` is exhausted before `limit` solutions are found and before the search tree finishes, ensuring truncated searches are never misclassified as uniquely solvable (`1`).

## Puzzle Generator (`SudokuGenerator`)
1. **Solved board**: Seeds Row 0 with a random permutation of `1..n` and solves via `SudokuSolver.solve`.
2. **Killer cages** (`KILLER_9X9`): Partitions all 81 cells into contiguous 2–5 cell cages with distinct digits, then merges any isolated 1-cell cages into adjacent cages of size <= 4 when digits remain distinct.
3. **Clue carving (`carveClues`)**:
   - Pass 1 removes rotationally symmetric cell pairs (`i`, `totalCells - 1 - i`) while `countSolutions(..., limit = 2, maxSteps = 50_000) == 1`.
   - Pass 2 removes individual clues (`maxSteps = 45_000`) if clues still exceed `targetClues`.
   - Invokes `checkCancelled()` each iteration for cooperative coroutine cancellation.
4. **Daily puzzle (`generateDaily(isoDate)`)**: Hashes an ISO date (`YYYY-MM-DD`) into a deterministic 64-bit seed and rotates across 7 variant/difficulty pairings (Classic Medium/Hard/Expert, Diagonal Medium/Hard, Killer Easy, Mini 6×6 Hard).

## Logical Coach Engine (`LogicalCoachEngine`)
`findNextHint(board, solution, variant, cages, userNotes)` inspects the current board and returns a two-step `CoachHint` (Step 1 nudge, Step 2 full explanation, plus optional direct placement or candidate eliminations). When `userNotes` for a cell are non-empty and contain `solution[cell]`, computed candidates are intersected with `userNotes` so the coach respects valid player eliminations.

Priority order:

| Priority | `CoachTechnique` | Behavior | Linked Guide ID |
|---|---|---|---|
| 1 | `FIX_MISTAKE` | Flags any user-placed digit contradicting `solution` | `null` |
| 2 | `KILLER_CAGE_SINGLE` | Last empty cell in a Killer cage solved by `cage.sum - placedSum` | `killer_math` |
| 3 | `NAKED_SINGLE` | Cell with exactly 1 candidate remaining | `naked_single` |
| 4 | `HIDDEN_SINGLE` | Digit appearing in only 1 cell of a full house (never Killer cages) | `hidden_single` |
| 5 | `KILLER_CAGE_COMBINATION` | Eliminates cage candidates absent from all valid sum combinations | `killer_math` |
| 6 | `POINTING_PAIR` | Box candidates restricted to 1 row/column eliminate from rest of line | `pointing_pair` |
| 7 | `BOX_LINE_REDUCTION` | Row/column candidates restricted to 1 box eliminate from rest of box | `pointing_pair` |
| 8 | `NAKED_PAIR` | Two cells sharing the exact same 2 candidates (includes Killer cages) | `naked_pair` |
| 9 | `HIDDEN_PAIR` | Two digits restricted to the same 2 cells in a full house | `hidden_pair` |
| 10 | `X_WING` | 9×9 rectangle of a digit restricted to 2 columns across 2 rows | `x_wing` |
| 11 | `XY_WING` | 9×9 pivot `{X,Y}` with pincers `{X,Z}` and `{Y,Z}` eliminating `Z` | `xy_wing` |
| 12 | `GUIDED_REVEAL` | Fallback revealing the most constrained cell when deeper forcing chains are needed | `null` |

## QoL Helpers & Protocols (`QoLHelpers`)

### Board String Import / Export
- `exportBoardString`: Compact 81-char (`9×9`) or 36-char (`6×6`) digit string (`0` for empty).
- `parseBoardString`: Accepts `0`, `.`, or `_` for blanks and ignores whitespace. Rejects inputs longer than `cellCount * 8 + 64`, out-of-range digits, or wrong cell counts without boxing.

### Custom Puzzle Validation & Grader
- `validateCustomPuzzle`: Enforces variant clue minimums (`17` Classic 9×9, `12` Diagonal X, `8` Mini 6×6), rejects starting conflicts, runs `SudokuSolver.countSolutions(..., limit = 2, maxSteps = 200_000)`, and rejects unsolvable (`0`), multi-solution (`> 1`), or truncated (`< 0`) puzzles.
- `gradeCustomPuzzle`: Simulates up to 140 logical steps using `LogicalCoachEngine` to estimate difficulty (`Easy` through `Master`) and list the notable human techniques required.

### Challenge-a-Friend Protocol
- Format: `ASCENT|<VARIANT>|<givens>|<seconds>|<mistakes>` (embedded inside a human-readable share block; disabled for `KILLER_9X9`).
- Parser hardening (`parseChallengeText`): Caps total text at 4,096 chars and matching line at 512 chars, splits with `limit = 6`, validates `SudokuVariant` (excluding `KILLER_9X9`) and `givens`, and bounds `seconds` to `0..604_800` (7 days) and `mistakes` to `0..999`.

### Other Helpers
- `killerCageCombinations(targetSum, cellCount, mustInclude, excluded)`: Sorted unique-digit combinations from `1..9` via pruned DFS.
- `findCompletedHouses`: Detects all filled, conflict-free rows, columns, boxes, diagonals, and Killer cages for completion pulse and chime triggers.
- `buildShareResultText`: Generates a spoiler-free share card using box clue-density emoji (`🟩`, `🟨`, `⬜`), time, mistakes, and hints.
