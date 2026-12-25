package com.ascentdooku.sudoku

import com.ascentdooku.sudoku.domain.guidebook.DrillMode
import com.ascentdooku.sudoku.domain.guidebook.GuidebookCatalog
import com.ascentdooku.sudoku.domain.model.CoachTechnique
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidebookCatalogTest {

    @Test
    fun allGuidebookItemsAndDrillsAreWellFormed() {
        assertTrue(GuidebookCatalog.allGuides.size >= 8)
        val ids = GuidebookCatalog.allGuides.map { it.id }
        assertEquals(ids.size, ids.toSet().size)

        for (guide in GuidebookCatalog.allGuides) {
            assertEquals(guide.diagram.rows * guide.diagram.cols, guide.diagram.cells.size)
            val drill = guide.drill
            assertEquals(drill.gridSize * drill.gridSize, drill.givens.size)
            assertTrue("Target cell must be empty in ${guide.id}", drill.givens[drill.targetCell] == 0)
            assertTrue("Target digit must be in 1..gridSize in ${guide.id}", drill.targetDigit in 1..drill.gridSize)
            if (drill.mode == DrillMode.ELIMINATE_CANDIDATE) {
                assertTrue(
                    "Elimination drill ${guide.id} must include target digit in notes",
                    drill.notes[drill.targetCell]?.contains(drill.targetDigit) == true
                )
            }
        }
    }

    @Test
    fun allCoachTechniqueGuideIdsResolveInCatalog() {
        for (technique in CoachTechnique.entries) {
            val guideId = technique.guideId ?: continue
            assertNotNull("Missing guide for $technique ($guideId)", GuidebookCatalog.byId(guideId))
        }
    }
}
