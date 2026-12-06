/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for the parts of the crop control that are arithmetic rather than drawing: the declared shape, the split of a
 * rotation into the turns and the straightening its controls show, and the position a screen reader announces.
 */
class CropAspectTest {

    @Test
    fun shouldReadTheDeclaredNotationAsItsShape() {
        assertEquals(CropAspect(16, 9), CropAspect.parse("16:9"))
        assertEquals(CropAspect(4, 3), CropAspect.parse(" 4 : 3 "))
    }

    @Test
    fun shouldReadAnEmptyNotationAsNothingToCropTo() {
        assertNull(CropAspect.parse(""))
    }

    @Test
    fun shouldRefuseANotationThatIsNotTwoWholeNumbers() {
        assertFailsWith<IllegalArgumentException> { CropAspect.parse("16x9") }
        assertFailsWith<IllegalArgumentException> { CropAspect.parse("a:9") }
        assertFailsWith<IllegalArgumentException> { CropAspect(0, 9) }
    }

    @Test
    fun shouldWriteItsShapeTheWayItIsDeclared() {
        assertEquals("16:9", CropAspect(16, 9).notation)
        assertEquals(16f / 9f, CropAspect(16, 9).ratio)
    }

    @Test
    fun shouldOfferLandscapeAndPortraitPresetsOnceEach() {
        assertTrue(CropAspect.SQUARE in CropAspect.PRESETS)
        assertTrue(CropAspect.PRESETS.any { it.ratio > 1f } && CropAspect.PRESETS.any { it.ratio < 1f })
        assertEquals(CropAspect.PRESETS.size, CropAspect.PRESETS.toSet().size)
    }

    @Test
    fun shouldKeepTheStraighteningWhenTurnedByQuarterTurns() {
        val turn = CropTurn().straightenedTo(5f).turnedBy(1)

        assertEquals(CropTurn(quarterTurns = 1, straighten = 5f), turn)
        assertEquals(95f, turn.degrees)
    }

    @Test
    fun shouldWrapQuarterTurnsBothWays() {
        assertEquals(3, CropTurn().turnedBy(-1).quarterTurns)
        assertEquals(0, CropTurn(quarterTurns = 3).turnedBy(1).quarterTurns)
    }

    @Test
    fun shouldClampTheStraighteningToHalfAQuarterTurn() {
        assertEquals(CropTurn.MAX_STRAIGHTEN, CropTurn().straightenedTo(80f).straighten)
        assertEquals(-CropTurn.MAX_STRAIGHTEN, CropTurn().straightenedTo(-80f).straighten)
    }

    @Test
    fun shouldKeepItsOwnSplitWhileItDescribesTheReportedAngle() {
        val leaning = CropTurn(quarterTurns = 1, straighten = CropTurn.MAX_STRAIGHTEN)

        assertEquals(leaning, leaning.following(135f), "135 degrees could be either neighbour; the split decides")
        assertEquals(CropTurn(quarterTurns = 3, straighten = -10f), CropTurn(3, -10f).following(260f))
    }

    @Test
    fun shouldFollowTheCropperWhenItTurnedWithoutTheControls() {
        val reset = CropTurn(quarterTurns = 2, straighten = 12f).following(0f)

        assertEquals(CropTurn(), reset)
        assertEquals(CropTurn(quarterTurns = 1, straighten = -3f), CropTurn().following(87f))
    }

    @Test
    fun shouldAnnounceThePositionAsWholePercentages() {
        val sentence =
            cropPosition(template = UiText.CROP_POSITION.text, width = 0.8f, height = 0.456f, left = 0.1f, top = 0.0f)

        assertEquals("80% wide and 46% tall, 10% from the left and 0% from the top", sentence)
    }
}
