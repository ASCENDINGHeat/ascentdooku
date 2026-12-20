package com.ascentdooku.sudoku.domain.model

enum class SudokuVariant(
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val gridSize: Int,
    val boxRows: Int,
    val boxCols: Int,
    val supportedDifficulties: List<Difficulty>
) {
    CLASSIC_9X9(
        displayName = "Classic 9×9",
        shortName = "Classic",
        subtitle = "Standard rows, columns, and 3×3 boxes",
        gridSize = 9,
        boxRows = 3,
        boxCols = 3,
        supportedDifficulties = listOf(
            Difficulty.EASY,
            Difficulty.MEDIUM,
            Difficulty.HARD,
            Difficulty.EXPERT,
            Difficulty.MASTER
        )
    ),
    DIAGONAL_9X9(
        displayName = "Diagonal X",
        shortName = "Diagonal",
        subtitle = "Main diagonals also contain digits 1–9",
        gridSize = 9,
        boxRows = 3,
        boxCols = 3,
        supportedDifficulties = listOf(
            Difficulty.EASY,
            Difficulty.MEDIUM,
            Difficulty.HARD,
            Difficulty.EXPERT,
            Difficulty.MASTER
        )
    ),
    KILLER_9X9(
        displayName = "Killer Sudoku",
        shortName = "Killer",
        subtitle = "Dashed cages with unique digits matching target sums",
        gridSize = 9,
        boxRows = 3,
        boxCols = 3,
        supportedDifficulties = listOf(
            Difficulty.EASY,
            Difficulty.MEDIUM,
            Difficulty.HARD,
            Difficulty.EXPERT,
            Difficulty.MASTER
        )
    ),
    MINI_6X6(
        displayName = "Mini 6×6",
        shortName = "Mini 6×6",
        subtitle = "Fast 6×6 grid with 2×3 boxes",
        gridSize = 6,
        boxRows = 2,
        boxCols = 3,
        supportedDifficulties = listOf(
            Difficulty.EASY,
            Difficulty.MEDIUM,
            Difficulty.HARD
        )
    );

    val cellCount: Int get() = gridSize * gridSize
}

enum class Difficulty(
    val displayName: String,
    val classicClues: Int,
    val diagonalClues: Int,
    val killerClues: Int,
    val miniClues: Int
) {
    EASY("Easy", classicClues = 40, diagonalClues = 36, killerClues = 16, miniClues = 16),
    MEDIUM("Medium", classicClues = 33, diagonalClues = 30, killerClues = 10, miniClues = 12),
    HARD("Hard", classicClues = 28, diagonalClues = 25, killerClues = 5, miniClues = 9),
    EXPERT("Expert", classicClues = 24, diagonalClues = 22, killerClues = 2, miniClues = 9),
    MASTER("Master", classicClues = 21, diagonalClues = 20, killerClues = 0, miniClues = 9);

    fun targetClues(variant: SudokuVariant): Int = when (variant) {
        SudokuVariant.CLASSIC_9X9 -> classicClues
        SudokuVariant.DIAGONAL_9X9 -> diagonalClues
        SudokuVariant.KILLER_9X9 -> killerClues
        SudokuVariant.MINI_6X6 -> miniClues
    }
}

data class KillerCage(
    val id: Int,
    val sum: Int,
    val cells: List<Int>
) {
    val anchorCell: Int get() = cells.minOrNull() ?: 0
}

data class SudokuPuzzle(
    val id: String,
    val variant: SudokuVariant,
    val difficulty: Difficulty,
    val givens: IntArray,
    val solution: IntArray,
    val cages: List<KillerCage> = emptyList(),
    val dailyDate: String? = null
) {
    val isDaily: Boolean get() = dailyDate != null

    val slotKey: String
        get() = if (dailyDate != null) "DAILY_$dailyDate" else variant.name

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SudokuPuzzle) return false
        return id == other.id &&
            variant == other.variant &&
            difficulty == other.difficulty &&
            givens.contentEquals(other.givens) &&
            solution.contentEquals(other.solution) &&
            cages == other.cages &&
            dailyDate == other.dailyDate
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + variant.hashCode()
        result = 31 * result + difficulty.hashCode()
        result = 31 * result + givens.contentHashCode()
        result = 31 * result + solution.contentHashCode()
        result = 31 * result + cages.hashCode()
        result = 31 * result + (dailyDate?.hashCode() ?: 0)
        return result
    }
}

enum class CoachTechnique(val displayName: String, val guideId: String?) {
    FIX_MISTAKE("Fix Mistake", null),
    NAKED_SINGLE("Naked Single", "naked_single"),
    HIDDEN_SINGLE("Hidden Single", "hidden_single"),
    KILLER_CAGE_SINGLE("Killer Cage Sum", "killer_math"),
    KILLER_CAGE_COMBINATION("Killer Cage Combinations", "killer_math"),
    NAKED_PAIR("Naked Pair", "naked_pair"),
    HIDDEN_PAIR("Hidden Pair", "hidden_pair"),
    POINTING_PAIR("Pointing Pair", "pointing_pair"),
    BOX_LINE_REDUCTION("Box-Line Reduction", "pointing_pair"),
    X_WING("X-Wing", "x_wing"),
    XY_WING("XY-Wing", "xy_wing"),
    GUIDED_REVEAL("Guided Cell Reveal", null)
}

data class CoachHint(
    val technique: CoachTechnique,
    val step1Nudge: String,
    val step2Explanation: String,
    val primaryCells: Set<Int>,
    val secondaryCells: Set<Int> = emptySet(),
    val targetDigit: Int? = null,
    val placementCell: Int? = null,
    val eliminations: Map<Int, Set<Int>> = emptyMap(),
    val revealedStep2: Boolean = false
)

data class MoveRecord(
    val index: Int,
    val prevValue: Int,
    val newValue: Int,
    val prevNotes: Set<Int>,
    val newNotes: Set<Int>,
    val clearedPeerNotes: Map<Int, Int> = emptyMap()
)
