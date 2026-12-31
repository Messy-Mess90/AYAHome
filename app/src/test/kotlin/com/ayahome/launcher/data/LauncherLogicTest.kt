package com.ayahome.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherLogicTest {

    @Test
    fun dockStartsEmptyAndSupportsUnlimitedAppsWithoutDuplicates() {
        var dock = emptyList<DockEntry>()
        assertTrue(dock.isEmpty())

        for (i in 1..30) {
            dock = DockOrderLogic.appendApp(dock, "com.game.app$i/.MainActivity")
        }
        assertEquals(30, dock.size)
        assertEquals("com.game.app1/.MainActivity", dock.first().componentFlatName)
        assertEquals("com.game.app30/.MainActivity", dock.last().componentFlatName)

        // Appending duplicate is a no-op
        val afterDup = DockOrderLogic.appendApp(dock, "com.game.app5/.MainActivity")
        assertEquals(30, afterDup.size)
    }

    @Test
    fun dockMoveAndRemovePreserveOrderAndClampBounds() {
        val initial = listOf(
            DockEntry("a/.A"),
            DockEntry("b/.B"),
            DockEntry("c/.C"),
            DockEntry("d/.D")
        )

        val shiftedRight = DockOrderLogic.moveApp(initial, fromIndex = 1, toIndex = 2)
        assertEquals(listOf("a/.A", "c/.C", "b/.B", "d/.D"), shiftedRight.map { it.componentFlatName })

        val clampedLeft = DockOrderLogic.moveApp(shiftedRight, fromIndex = 0, toIndex = -5)
        assertEquals(shiftedRight, clampedLeft)

        val removed = DockOrderLogic.removeApp(shiftedRight, "c/.C")
        assertEquals(listOf("a/.A", "b/.B", "d/.D"), removed.map { it.componentFlatName })
    }

    @Test
    fun widgetGridPlacesWithoutOverlapAndClampsStrictlyAboveDock() {
        val first = WidgetGridLogic.placeNewWidget(
            existing = emptyList(),
            appWidgetId = 1,
            providerFlatName = "com.clock/.Widget",
            desiredColSpan = 4,
            desiredRowSpan = 2,
            gridCols = 8,
            gridRows = 3
        )
        assertEquals(0, first.col)
        assertEquals(0, first.row)

        val second = WidgetGridLogic.placeNewWidget(
            existing = listOf(first),
            appWidgetId = 2,
            providerFlatName = "com.weather/.Widget",
            desiredColSpan = 4,
            desiredRowSpan = 2,
            gridCols = 8,
            gridRows = 3
        )
        assertFalse(WidgetGridLogic.overlaps(first, second))
        assertEquals(4, second.col)
        assertEquals(0, second.row)

        // Moving far past bottom/right edge clamps strictly inside the 8x3 canvas
        val moved = WidgetGridLogic.moveWidget(
            placements = listOf(first),
            appWidgetId = 1,
            deltaCol = 50,
            deltaRow = 50,
            gridCols = 8,
            gridRows = 3
        ).single()
        assertEquals(4, moved.col)
        assertEquals(1, moved.row)
        assertEquals(8, moved.col + moved.colSpan)
        assertEquals(3, moved.row + moved.rowSpan)

        // Resizing past bounds clamps cleanly
        val resized = WidgetGridLogic.resizeWidget(
            placements = listOf(moved),
            appWidgetId = 1,
            deltaColSpan = 10,
            deltaRowSpan = 10,
            gridCols = 8,
            gridRows = 3
        ).single()
        assertEquals(8, resized.colSpan)
        assertEquals(3, resized.rowSpan)
        assertEquals(0, resized.col)
        assertEquals(0, resized.row)
    }

    @Test
    fun secondaryDisplayClassifierFiltersPhantomInternalStubsButAllowsRealDualScreens() {
        // Odin2 phantom internal QCM display stub: "Built-in Screen" with only 1 touchscreen
        assertFalse(
            com.ayahome.launcher.system.SecondaryDisplayClassifier.isGenuineSecondaryDisplay(
                displayId = 4,
                state = 2, // STATE_ON
                flags = 8, // FLAG_PRESENTATION
                name = "Built-in Screen",
                connectionToSinkType = 0, // CONNECTION_TO_SINK_UNKNOWN
                manufacturerPnpId = "QCM",
                touchscreenCount = 1,
                allowAnyActiveSecondary = false
            )
        )

        // Real dual-screen handheld (e.g. AYN Thor / AYANEO Pocket DS): 2 touchscreens
        assertTrue(
            com.ayahome.launcher.system.SecondaryDisplayClassifier.isGenuineSecondaryDisplay(
                displayId = 4,
                state = 2,
                flags = 8,
                name = "Built-in Screen",
                connectionToSinkType = 0,
                manufacturerPnpId = "QCM",
                touchscreenCount = 2,
                allowAnyActiveSecondary = false
            )
        )

        // Real external USB-C / HDMI display or simulated secondary display
        assertTrue(
            com.ayahome.launcher.system.SecondaryDisplayClassifier.isGenuineSecondaryDisplay(
                displayId = 2,
                state = 2,
                flags = 8,
                name = "HDMI Screen",
                connectionToSinkType = 2, // CONNECTION_TO_SINK_DIRECT
                manufacturerPnpId = "DEL",
                touchscreenCount = 1,
                allowAnyActiveSecondary = false
            )
        )
    }

    @Test
    fun otaSemverComparisonIdentifiesStrictlyNewerReleases() {
        assertTrue(com.ayahome.launcher.update.OtaUpdateManager.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(com.ayahome.launcher.update.OtaUpdateManager.isNewerVersion("1.10.0", "1.9.0"))
        assertTrue(com.ayahome.launcher.update.OtaUpdateManager.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(com.ayahome.launcher.update.OtaUpdateManager.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(com.ayahome.launcher.update.OtaUpdateManager.isNewerVersion("0.9.9", "1.0.0"))
    }
}
