package com.rendyhd.vicu.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How packed a task list widget draws: the tick is sized from the point size of the text beside it,
 * never as a fixed mark, and the point sizes and row padding decide how many rows fit.
 */
class WidgetDensityTest {

    private fun look(taskPoints: Int = 13, titlePoints: Int = 17, rowPaddingDp: Int = 2) =
        WidgetLook(taskPoints = taskPoints, titlePoints = titlePoints, rowPaddingDp = rowPaddingDp)

    @Test
    fun `the tick follows the task text down to a dot-sized floor`() {
        for (points in WidgetLook.MIN_POINTS..WidgetLook.MAX_POINTS) {
            val drawn = tickImageDp(look(taskPoints = points))
            assertTrue("$points pt text drew a $drawn dp tick", drawn <= maxOf(points, 12))
            assertTrue(drawn >= 12)
        }
    }

    @Test
    fun `the default look draws a tick the size of its task text`() {
        assertEquals(13, tickImageDp(WidgetLook.DEFAULT))
        assertEquals(12, tickImageDp(look(taskPoints = 10)))
        assertEquals(24, tickImageDp(look(taskPoints = 32)))
    }

    @Test
    fun `the tick stays pressable however small the text`() {
        for (points in WidgetLook.MIN_POINTS..WidgetLook.MAX_POINTS) {
            val touch = tickTouchDp(look(taskPoints = points))
            assertTrue(touch >= 24)
            assertTrue(touch >= tickImageDp(look(taskPoints = points)))
        }
    }

    @Test
    fun `the header buttons follow the title instead of a fixed height`() {
        assertEquals(26, buttonHeightDp(look(titlePoints = 17)))
        assertEquals(26, buttonHeightDp(look(titlePoints = 8)))
        assertEquals(36, buttonHeightDp(look(titlePoints = 32)))
        // The icon always fits inside its pill.
        assertTrue(buttonIconDp(WidgetLook.DEFAULT) < buttonHeightDp(WidgetLook.DEFAULT))
    }

    @Test
    fun `flush rows also pack the widget's own padding and header gap`() {
        assertEquals(14, outerPaddingDp(WidgetLook.DEFAULT))
        assertEquals(10, outerPaddingDp(look(rowPaddingDp = 0)))
        assertEquals(6, headerGapDp(WidgetLook.DEFAULT))
        assertEquals(2, headerGapDp(look(rowPaddingDp = 0)))
        // Rows at the default text size cost their text line plus 4 dp, not the old 8 dp + 22 dp mark.
        val packed = 2 * look(rowPaddingDp = 0).rowPaddingDp + outerPaddingDp(look(rowPaddingDp = 0))
        val roomy = 2 * WidgetLook.DEFAULT.rowPaddingDp + outerPaddingDp(WidgetLook.DEFAULT)
        assertEquals(10, packed)
        assertEquals(18, roomy)
    }

    @Test
    fun `a saved look keeps the app's circle and the default point sizes`() {
        assertEquals(WidgetTickShape.CIRCLE, WidgetLook.DEFAULT.tickShape)
        assertEquals(2, WidgetLook.DEFAULT.rowPaddingDp)
        assertEquals(
            listOf(13, 20, WidgetTickShape.CIRCLE, 0),
            kotlinx.serialization.json.Json.decodeFromString<WidgetLook>(
                """{"taskPoints":13,"titlePoints":20,"tickShape":"CIRCLE","rowPaddingDp":0}""",
            ).let { listOf(it.taskPoints, it.titlePoints, it.tickShape, it.rowPaddingDp) },
        )
    }
}
