package com.ascentdooku.sudoku.domain.guidebook

enum class StrategyTier(val displayName: String) {
    FUNDAMENTALS("Fundamentals"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced"),
    VARIANTS("Variant Mastery")
}

data class DiagramCell(
    val value: Int = 0,
    val notes: Set<Int> = emptySet(),
    val isHighlighted: Boolean = false,
    val isSecondary: Boolean = false,
    val eliminatedNotes: Set<Int> = emptySet()
)

data class MiniDiagram(
    val rows: Int,
    val cols: Int,
    val cells: List<DiagramCell>,
    val caption: String
)

enum class DrillMode {
    PLACE_DIGIT,
    ELIMINATE_CANDIDATE
}

data class PracticeDrill(
    val gridSize: Int,
    val prompt: String,
    val mode: DrillMode,
    val givens: List<Int>,
    val notes: Map<Int, Set<Int>> = emptyMap(),
    val highlightCells: Set<Int> = emptySet(),
    val targetCell: Int,
    val targetDigit: Int,
    val successExplanation: String
)

data class StrategyGuide(
    val id: String,
    val title: String,
    val tier: StrategyTier,
    val summary: String,
    val howToSpot: List<String>,
    val diagram: MiniDiagram,
    val drill: PracticeDrill
)

object GuidebookCatalog {

    val allGuides: List<StrategyGuide> = listOf(
        StrategyGuide(
            id = "naked_single",
            title = "Naked Single",
            tier = StrategyTier.FUNDAMENTALS,
            summary = "When a cell has only one possible candidate left because all other digits appear in its row, column, or box.",
            howToSpot = listOf(
                "Scan rows, columns, and boxes with 6+ filled digits first.",
                "Count which digits 1–9 are already visible to the empty cell.",
                "If only one digit is missing from its peers, place it immediately."
            ),
            diagram = MiniDiagram(
                rows = 3,
                cols = 3,
                cells = listOf(
                    DiagramCell(value = 1), DiagramCell(value = 4), DiagramCell(value = 7),
                    DiagramCell(value = 2), DiagramCell(notes = setOf(5), isHighlighted = true), DiagramCell(value = 8),
                    DiagramCell(value = 3), DiagramCell(value = 6), DiagramCell(value = 9)
                ),
                caption = "Center cell can only be 5 — all other digits 1–9 already occupy the box."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "Find the Naked Single in the highlighted cell (R2C3) and place the only valid digit (1–6).",
                mode = DrillMode.PLACE_DIGIT,
                givens = listOf(
                    1, 2, 3, 4, 5, 6,
                    4, 5, 0, 1, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                highlightCells = setOf(8),
                targetCell = 8,
                targetDigit = 6,
                successExplanation = "Row 2 already has 1, 2, 3, 4, 5 — so R2C3 must be 6!"
            )
        ),
        StrategyGuide(
            id = "hidden_single",
            title = "Hidden Single",
            tier = StrategyTier.FUNDAMENTALS,
            summary = "A cell may have several candidates, yet one of its digits cannot go anywhere else in its row, column, or box.",
            howToSpot = listOf(
                "Pick a digit (e.g., 7) and cross-hatch rows and columns through a box.",
                "Even if a cell holds notes {2, 7, 9}, if 7 appears nowhere else in that unit, 7 is forced there.",
                "Hidden Singles are the #1 workhorse for Medium and Hard puzzles."
            ),
            diagram = MiniDiagram(
                rows = 3,
                cols = 3,
                cells = listOf(
                    DiagramCell(value = 9), DiagramCell(notes = setOf(2, 4)), DiagramCell(notes = setOf(2, 4)),
                    DiagramCell(notes = setOf(1, 4, 7), isHighlighted = true), DiagramCell(value = 3), DiagramCell(value = 8),
                    DiagramCell(value = 5), DiagramCell(notes = setOf(1, 2)), DiagramCell(value = 6)
                ),
                caption = "Digit 7 only appears in R2C1 inside this box, making it a Hidden Single."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "In Row 1, digit 4 can only fit in ONE empty cell. Select it and place 4.",
                mode = DrillMode.PLACE_DIGIT,
                givens = listOf(
                    0, 2, 0, 0, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                notes = mapOf(
                    0 to setOf(1, 3),
                    2 to setOf(1, 3),
                    3 to setOf(1, 3, 4)
                ),
                highlightCells = setOf(0, 2, 3),
                targetCell = 3,
                targetDigit = 4,
                successExplanation = "Columns 1 and 3 already have 4s (at R2C1 and R4C3), so R1C4 is the Hidden Single for 4!"
            )
        ),
        StrategyGuide(
            id = "naked_pair",
            title = "Naked Pair",
            tier = StrategyTier.INTERMEDIATE,
            summary = "Two cells in the same unit contain the exact same pair of candidates {A, B}. Those two digits are locked to those two cells.",
            howToSpot = listOf(
                "Look for two bi-value cells (exactly 2 pencil marks) in the same row, column, or box.",
                "If both cells are {3, 8}, one must be 3 and the other must be 8.",
                "Eliminate 3 and 8 from all other cells in that shared unit."
            ),
            diagram = MiniDiagram(
                rows = 1,
                cols = 6,
                cells = listOf(
                    DiagramCell(value = 1),
                    DiagramCell(notes = setOf(3, 8), isHighlighted = true),
                    DiagramCell(notes = setOf(2, 3, 8), isSecondary = true, eliminatedNotes = setOf(3, 8)),
                    DiagramCell(value = 5),
                    DiagramCell(notes = setOf(3, 8), isHighlighted = true),
                    DiagramCell(value = 6)
                ),
                caption = "The {3, 8} Naked Pair eliminates 3 and 8 from the middle cell, leaving 2."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "Cells R1C1 and R1C3 form a Naked Pair {1, 3}. Use that elimination to place the forced digit in R1C4!",
                mode = DrillMode.PLACE_DIGIT,
                givens = listOf(
                    0, 2, 0, 0, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                notes = mapOf(
                    0 to setOf(1, 3),
                    2 to setOf(1, 3),
                    3 to setOf(1, 3, 4)
                ),
                highlightCells = setOf(0, 2, 3),
                targetCell = 3,
                targetDigit = 4,
                successExplanation = "Removing {1, 3} from R1C4 leaves only 4 — Naked Pair in action!"
            )
        ),
        StrategyGuide(
            id = "hidden_pair",
            title = "Hidden Pair",
            tier = StrategyTier.INTERMEDIATE,
            summary = "Two digits in a unit only appear as candidates in the same two cells — so all other candidates in those two cells can be erased.",
            howToSpot = listOf(
                "Track where each missing digit can go in a unit.",
                "If digits 6 and 9 only appear in R3C2 and R3C8, no other digit can live in those two cells.",
                "Strip away extra pencil marks to expose Naked Singles or Pairs."
            ),
            diagram = MiniDiagram(
                rows = 1,
                cols = 5,
                cells = listOf(
                    DiagramCell(notes = setOf(2, 4)),
                    DiagramCell(notes = setOf(2, 6, 9), isHighlighted = true, eliminatedNotes = setOf(2)),
                    DiagramCell(value = 1),
                    DiagramCell(notes = setOf(4, 6, 9), isHighlighted = true, eliminatedNotes = setOf(4)),
                    DiagramCell(notes = setOf(2, 4, 5))
                ),
                caption = "6 and 9 only appear in cells 2 & 4, so 2 and 4 can be stripped from them."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "In Row 1, digits 1 & 3 only appear in R1C1 and R1C3 (Hidden Pair). Eliminate the extra candidate 4 from R1C1!",
                mode = DrillMode.ELIMINATE_CANDIDATE,
                givens = listOf(
                    0, 2, 0, 0, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                notes = mapOf(
                    0 to setOf(1, 3, 4),
                    2 to setOf(1, 3, 4),
                    3 to setOf(4)
                ),
                highlightCells = setOf(0, 2),
                targetCell = 0,
                targetDigit = 4,
                successExplanation = "Great! Stripping 4 from R1C1 leaves the clean {1, 3} pair."
            )
        ),
        StrategyGuide(
            id = "pointing_pair",
            title = "Pointing Pairs & Box-Line Reduction",
            tier = StrategyTier.INTERMEDIATE,
            summary = "When a digit's candidates inside a box all align on one row or column, it locks that line outside the box (and vice versa).",
            howToSpot = listOf(
                "Inside a 3×3 box, check if all spots for digit d lie on a single row or column.",
                "If so, eliminate d from every cell on that row/column outside the box.",
                "Reverse (Box-Line): if a row's only spots for d are inside one box, eliminate d from the rest of that box."
            ),
            diagram = MiniDiagram(
                rows = 3,
                cols = 6,
                cells = listOf(
                    DiagramCell(notes = setOf(7), isHighlighted = true), DiagramCell(notes = setOf(7), isHighlighted = true), DiagramCell(value = 2), DiagramCell(notes = setOf(4, 7), isSecondary = true, eliminatedNotes = setOf(7)), DiagramCell(value = 9), DiagramCell(value = 1),
                    DiagramCell(value = 3), DiagramCell(value = 5), DiagramCell(value = 8), DiagramCell(value = 6), DiagramCell(value = 2), DiagramCell(value = 4),
                    DiagramCell(value = 9), DiagramCell(value = 1), DiagramCell(value = 4), DiagramCell(value = 8), DiagramCell(value = 5), DiagramCell(value = 3)
                ),
                caption = "In Box 1, digit 7 is locked to Row 1, eliminating 7 from R1C4."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "In Box 1, digit 1 is locked onto Row 1 (R1C1 & R1C3). Eliminate 1 from R1C4!",
                mode = DrillMode.ELIMINATE_CANDIDATE,
                givens = listOf(
                    0, 2, 0, 0, 5, 6,
                    4, 5, 6, 0, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                notes = mapOf(
                    0 to setOf(1, 3),
                    2 to setOf(1, 3),
                    3 to setOf(1, 4),
                    9 to setOf(1, 4)
                ),
                highlightCells = setOf(0, 2, 3),
                targetCell = 3,
                targetDigit = 1,
                successExplanation = "Pointing Pair! Because Box 1 must place 1 in Row 1, R1C4 cannot be 1."
            )
        ),
        StrategyGuide(
            id = "x_wing",
            title = "X-Wing",
            tier = StrategyTier.ADVANCED,
            summary = "When a digit has exactly 2 candidate spots in two different rows, and they align in the exact same two columns, forming a rectangle.",
            howToSpot = listOf(
                "Highlight one digit at a time across the whole 9×9 grid.",
                "Find two rows where that digit appears in only 2 columns — and both rows share the same 2 columns.",
                "The digit must occupy opposite corners of the rectangle, so eliminate it from all other cells in those two columns."
            ),
            diagram = MiniDiagram(
                rows = 3,
                cols = 4,
                cells = listOf(
                    DiagramCell(notes = setOf(6), isHighlighted = true), DiagramCell(value = 1), DiagramCell(notes = setOf(6), isHighlighted = true), DiagramCell(value = 8),
                    DiagramCell(notes = setOf(2, 6), isSecondary = true, eliminatedNotes = setOf(6)), DiagramCell(value = 4), DiagramCell(notes = setOf(3, 6), isSecondary = true, eliminatedNotes = setOf(6)), DiagramCell(value = 9),
                    DiagramCell(notes = setOf(6), isHighlighted = true), DiagramCell(value = 7), DiagramCell(notes = setOf(6), isHighlighted = true), DiagramCell(value = 5)
                ),
                caption = "Rows 1 & 3 lock digit 6 to Columns 1 & 3, eliminating 6 from Row 2 in those columns."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "An X-Wing on digit 3 locks Columns 1 & 3 in Rows 1 & 5. Eliminate candidate 3 from R3C1!",
                mode = DrillMode.ELIMINATE_CANDIDATE,
                givens = listOf(
                    0, 2, 0, 4, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    0, 0, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    0, 1, 0, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                notes = mapOf(
                    0 to setOf(1, 3),
                    2 to setOf(1, 3),
                    12 to setOf(2, 3),
                    13 to setOf(2, 3),
                    24 to setOf(2, 3),
                    26 to setOf(2, 3)
                ),
                highlightCells = setOf(0, 2, 24, 26, 12),
                targetCell = 12,
                targetDigit = 3,
                successExplanation = "Spot-on X-Wing! Eliminating 3 from R3C1 immediately leaves 2."
            )
        ),
        StrategyGuide(
            id = "xy_wing",
            title = "XY-Wing (Y-Wing)",
            tier = StrategyTier.ADVANCED,
            summary = "A 3-cell chain of bi-value cells: Pivot {X,Y} sees Pincer 1 {X,Z} and Pincer 2 {Y,Z}. Any cell seeing both pincers cannot be Z.",
            howToSpot = listOf(
                "Look for a bi-value Pivot cell {X,Y} that shares a unit with two other bi-value cells.",
                "One pincer has {X,Z} and the other has {Y,Z} (same Z, different X/Y).",
                "Whether the Pivot is X or Y, one of the pincers MUST be Z — so eliminate Z from all cells visible to both pincers."
            ),
            diagram = MiniDiagram(
                rows = 2,
                cols = 3,
                cells = listOf(
                    DiagramCell(notes = setOf(2, 5), isHighlighted = true),
                    DiagramCell(value = 8),
                    DiagramCell(notes = setOf(2, 9), isHighlighted = true),
                    DiagramCell(notes = setOf(5, 9), isHighlighted = true),
                    DiagramCell(value = 4),
                    DiagramCell(notes = setOf(3, 9), isSecondary = true, eliminatedNotes = setOf(9))
                ),
                caption = "Pivot {2,5} links {2,9} and {5,9}, eliminating 9 from the bottom-right cell."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "Pivot R1C1 {1,2} links pincers R1C4 {1,4} and R2C1 {2,4}. Eliminate 4 from R2C4 (which sees both pincers)!",
                mode = DrillMode.ELIMINATE_CANDIDATE,
                givens = listOf(
                    0, 3, 5, 0, 6, 0,
                    0, 5, 6, 0, 1, 3,
                    2, 6, 1, 5, 3, 4,
                    5, 4, 3, 2, 6, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 2, 4, 3, 5, 1
                ),
                notes = mapOf(
                    0 to setOf(1, 2),
                    3 to setOf(1, 4),
                    6 to setOf(2, 4),
                    9 to setOf(3, 4)
                ),
                highlightCells = setOf(0, 3, 6, 9),
                targetCell = 9,
                targetDigit = 4,
                successExplanation = "Textbook XY-Wing! Either R1C4 or R2C1 must be 4, so R2C4 cannot be 4."
            )
        ),
        StrategyGuide(
            id = "diagonal_mastery",
            title = "Diagonal X Intersections",
            tier = StrategyTier.VARIANTS,
            summary = "In Diagonal (X-Sudoku), the two main diagonals act as two extra 9-cell houses — and the center cell R5C5 belongs to both!",
            howToSpot = listOf(
                "Treat the center cell (R5C5) as the most powerful hub: it sees 32 peers instead of 20.",
                "Any digit placed in Box 5 off the diagonals forces that digit onto the diagonals in corner boxes.",
                "Check Hidden Singles along both diagonals early — they often break open stalled boards."
            ),
            diagram = MiniDiagram(
                rows = 3,
                cols = 3,
                cells = listOf(
                    DiagramCell(value = 4, isSecondary = true), DiagramCell(value = 0), DiagramCell(notes = setOf(4), isHighlighted = true),
                    DiagramCell(value = 0), DiagramCell(notes = setOf(4), isHighlighted = true), DiagramCell(value = 0),
                    DiagramCell(notes = setOf(4), isHighlighted = true), DiagramCell(value = 0), DiagramCell(value = 4, isSecondary = true)
                ),
                caption = "Center cell sits on both diagonals — digits placed on either diagonal restrict it immediately."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "Apply diagonal-style elimination: R1C1 is 1, R2C2 is 5, R4C4 is 2, R5C5 is 4, R6C6 is 3. Place the missing main-diagonal digit in R3C3!",
                mode = DrillMode.PLACE_DIGIT,
                givens = listOf(
                    1, 2, 3, 4, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    2, 3, 0, 5, 1, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 1, 2, 3
                ),
                highlightCells = setOf(0, 7, 14, 21, 28, 35),
                targetCell = 14,
                targetDigit = 6,
                successExplanation = "The main diagonal already holds 1, 5, 2, 4, 3 — leaving 6 for R3C3!"
            )
        ),
        StrategyGuide(
            id = "killer_math",
            title = "Killer Cage Math & Rule of 45",
            tier = StrategyTier.VARIANTS,
            summary = "Every row, column, and 3×3 box sums to 45. Combine unique cage sum pairs (like 3 = 1+2, 17 = 8+9) with the Rule of 45 to crack empty grids.",
            howToSpot = listOf(
                "Memorize unique 2-cell sums: 3={1,2}, 4={1,3}, 16={7,9}, 17={8,9}.",
                "Memorize unique 3-cell sums: 6={1,2,3}, 7={1,2,4}, 23={6,8,9}, 24={7,8,9}.",
                "Rule of 45 (Innies/Outies): sum all cages inside a 3×3 box. If one cell pokes out, Outie = (Sum of Cages) − 45!"
            ),
            diagram = MiniDiagram(
                rows = 2,
                cols = 3,
                cells = listOf(
                    DiagramCell(notes = setOf(8, 9), isHighlighted = true),
                    DiagramCell(notes = setOf(8, 9), isHighlighted = true),
                    DiagramCell(value = 7),
                    DiagramCell(notes = setOf(1, 2), isSecondary = true),
                    DiagramCell(notes = setOf(1, 2), isSecondary = true),
                    DiagramCell(value = 5)
                ),
                caption = "A 2-cell cage summing to 17 must be {8,9}; a 2-cell cage summing to 3 must be {1,2}."
            ),
            drill = PracticeDrill(
                gridSize = 6,
                prompt = "A 2-cell Killer cage (R1C1 + R1C2) sums to 3, and R1C2 is already 2. Place the forced digit in R1C1!",
                mode = DrillMode.PLACE_DIGIT,
                givens = listOf(
                    0, 2, 3, 4, 5, 6,
                    4, 5, 6, 1, 2, 3,
                    2, 3, 1, 5, 6, 4,
                    5, 6, 4, 2, 3, 1,
                    3, 1, 2, 6, 4, 5,
                    6, 4, 5, 3, 1, 2
                ),
                highlightCells = setOf(0, 1),
                targetCell = 0,
                targetDigit = 1,
                successExplanation = "3 − 2 = 1! Cage arithmetic lets you deduce digits without even checking peers."
            )
        )
    )

    fun byId(id: String): StrategyGuide? = allGuides.firstOrNull { it.id == id }
}
