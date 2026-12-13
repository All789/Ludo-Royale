package com.example.domain.ludo

data class GridCell(val row: Int, val col: Int)

object LudoBoardGeometry {

    const val GRID_SIZE = 15
    const val PROGRESS_YARD = -1
    const val PROGRESS_HOME = 56

    // 52-cell clockwise outer track on a 15x15 grid (rows 0..14, cols 0..14)
    val mainTrack: List<GridCell> = listOf(
        // 0..4: Red arm top row moving right
        GridCell(6, 1), GridCell(6, 2), GridCell(6, 3), GridCell(6, 4), GridCell(6, 5),
        // 5..10: Top arm left col moving up
        GridCell(5, 6), GridCell(4, 6), GridCell(3, 6), GridCell(2, 6), GridCell(1, 6), GridCell(0, 6),
        // 11: Top middle
        GridCell(0, 7),
        // 12..17: Top arm right col moving down (Green start at 13 -> (1,8))
        GridCell(0, 8), GridCell(1, 8), GridCell(2, 8), GridCell(3, 8), GridCell(4, 8), GridCell(5, 8),
        // 18..23: Right arm top row moving right
        GridCell(6, 9), GridCell(6, 10), GridCell(6, 11), GridCell(6, 12), GridCell(6, 13), GridCell(6, 14),
        // 24: Right middle
        GridCell(7, 14),
        // 25..30: Right arm bottom row moving left (Yellow start at 26 -> (8,13))
        GridCell(8, 14), GridCell(8, 13), GridCell(8, 12), GridCell(8, 11), GridCell(8, 10), GridCell(8, 9),
        // 31..36: Bottom arm right col moving down
        GridCell(9, 8), GridCell(10, 8), GridCell(11, 8), GridCell(12, 8), GridCell(13, 8), GridCell(14, 8),
        // 37: Bottom middle
        GridCell(14, 7),
        // 38..43: Bottom arm left col moving up (Blue start at 39 -> (13,6))
        GridCell(14, 6), GridCell(13, 6), GridCell(12, 6), GridCell(11, 6), GridCell(10, 6), GridCell(9, 6),
        // 44..49: Left arm bottom row moving left
        GridCell(8, 5), GridCell(8, 4), GridCell(8, 3), GridCell(8, 2), GridCell(8, 1), GridCell(8, 0),
        // 50: Left middle
        GridCell(7, 0),
        // 51: Top-left corner connecting back to 0 -> (6,1)
        GridCell(6, 0)
    )

    val startTrackIndices: Set<Int> = setOf(0, 13, 26, 39)
    val starSafeTrackIndices: Set<Int> = setOf(8, 21, 34, 47)
    val safeTrackIndices: Set<Int> = startTrackIndices + starSafeTrackIndices

    val homeStretches: Map<LudoColor, List<GridCell>> = mapOf(
        LudoColor.RED to listOf(GridCell(7, 1), GridCell(7, 2), GridCell(7, 3), GridCell(7, 4), GridCell(7, 5)),
        LudoColor.GREEN to listOf(GridCell(1, 7), GridCell(2, 7), GridCell(3, 7), GridCell(4, 7), GridCell(5, 7)),
        LudoColor.YELLOW to listOf(GridCell(7, 13), GridCell(7, 12), GridCell(7, 11), GridCell(7, 10), GridCell(7, 9)),
        LudoColor.BLUE to listOf(GridCell(13, 7), GridCell(12, 7), GridCell(11, 7), GridCell(10, 7), GridCell(9, 7))
    )

    // Center coordinates (in 0..15 cell units) for the 4 tokens in each house yard
    val yardTokenCenters: Map<LudoColor, List<Pair<Float, Float>>> = mapOf(
        LudoColor.RED to listOf(2.15f to 2.15f, 3.85f to 2.15f, 2.15f to 3.85f, 3.85f to 3.85f),
        LudoColor.GREEN to listOf(11.15f to 2.15f, 12.85f to 2.15f, 11.15f to 3.85f, 12.85f to 3.85f),
        LudoColor.YELLOW to listOf(11.15f to 11.15f, 12.85f to 11.15f, 11.15f to 12.85f, 12.85f to 12.85f),
        LudoColor.BLUE to listOf(2.15f to 11.15f, 3.85f to 11.15f, 2.15f to 12.85f, 3.85f to 12.85f)
    )

    // Resting triangle center coordinates (col, row) for finished tokens at progress == 56
    private val finishedTokenCenters: Map<LudoColor, List<Pair<Float, Float>>> = mapOf(
        LudoColor.RED to listOf(6.48f to 7.18f, 6.48f to 7.82f, 6.82f to 7.50f, 6.26f to 7.50f),
        LudoColor.GREEN to listOf(7.18f to 6.48f, 7.82f to 6.48f, 7.50f to 6.82f, 7.50f to 6.26f),
        LudoColor.YELLOW to listOf(8.52f to 7.18f, 8.52f to 7.82f, 8.18f to 7.50f, 8.74f to 7.50f),
        LudoColor.BLUE to listOf(7.18f to 8.52f, 7.82f to 8.52f, 7.50f to 8.18f, 7.50f to 8.74f)
    )

    fun toTrackIndex(color: LudoColor, progress: Int): Int? {
        if (progress !in 0..50) return null
        return (color.startIndex + progress) % mainTrack.size
    }

    fun isSafeProgress(color: LudoColor, progress: Int): Boolean {
        if (progress < 0 || progress >= 51) return true
        val trackIdx = toTrackIndex(color, progress) ?: return true
        return trackIdx in safeTrackIndices
    }

    /**
     * Returns (col, row) in fractional grid units (0f..15f), where cell (r, c) center is (c + 0.5f, r + 0.5f).
     */
    fun getBoardCenter(color: LudoColor, tokenIndex: Int, progress: Int): Pair<Float, Float> {
        return when {
            progress < 0 -> yardTokenCenters[color]!![tokenIndex.coerceIn(0, 3)]
            progress <= 50 -> {
                val cell = mainTrack[toTrackIndex(color, progress)!!]
                (cell.col + 0.5f) to (cell.row + 0.5f)
            }
            progress <= 55 -> {
                val cell = homeStretches[color]!![progress - 51]
                (cell.col + 0.5f) to (cell.row + 0.5f)
            }
            else -> finishedTokenCenters[color]!![tokenIndex.coerceIn(0, 3)]
        }
    }

    /**
     * Returns the exact sequence of intermediate board coordinates from [fromProgress] to [toProgress]
     * so token animations hop cell-by-cell along the Ludo track.
     */
    fun getStepPath(
        color: LudoColor,
        tokenIndex: Int,
        fromProgress: Int,
        toProgress: Int
    ): List<Pair<Float, Float>> {
        if (fromProgress == toProgress) return listOf(getBoardCenter(color, tokenIndex, toProgress))
        if (fromProgress < 0 && toProgress == 0) {
            return listOf(getBoardCenter(color, tokenIndex, 0))
        }
        if (toProgress < 0) {
            // Captured back to yard
            return listOf(getBoardCenter(color, tokenIndex, PROGRESS_YARD))
        }
        val path = mutableListOf<Pair<Float, Float>>()
        for (p in (fromProgress + 1)..toProgress) {
            path.add(getBoardCenter(color, tokenIndex, p))
        }
        return path
    }

    /**
     * Number of 90-degree clockwise rotations needed to place [bottomLeftColor]
     * in the bottom-left corner (where BLUE sits at 0 turns).
     */
    fun quarterTurnsForBottomLeft(bottomLeftColor: LudoColor): Int =
        (LudoColor.BLUE.houseOrdinal - bottomLeftColor.houseOrdinal + 4) % 4

    /**
     * Rotates a fractional board coordinate (in 0f..15f space) clockwise by [quarterTurns] * 90°.
     */
    fun rotatePoint(col: Float, row: Float, quarterTurns: Int): Pair<Float, Float> =
        when ((quarterTurns % 4 + 4) % 4) {
            1 -> (GRID_SIZE - row) to col
            2 -> (GRID_SIZE - col) to (GRID_SIZE - row)
            3 -> row to (GRID_SIZE - col)
            else -> col to row
        }
}
