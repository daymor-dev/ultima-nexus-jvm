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

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A rotation split the way the crop control presents it: whole quarter turns from its buttons, plus a straightening
 * angle from its slider.
 *
 * The cropper itself knows only one angle. Splitting it here keeps the slider still while the buttons turn the picture,
 * and keeps the buttons from losing the straightening — at exactly half a quarter turn the one angle could belong to
 * either neighbour, and only the split remembers which.
 *
 * @property quarterTurns clockwise quarter turns, from 0 to 3.
 * @property straighten the fine angle on top of them, in degrees, within [MAX_STRAIGHTEN] either way.
 */
internal data class CropTurn(val quarterTurns: Int = 0, val straighten: Float = 0f) {

    /** The whole clockwise rotation, in degrees. */
    val degrees: Float
        get() = quarterTurns * QUARTER_TURN + straighten

    /**
     * This rotation turned by whole quarter turns, the straightening kept.
     *
     * @param quarters clockwise quarter turns, negative to turn the other way.
     * @return the turned rotation.
     */
    fun turnedBy(quarters: Int): CropTurn = copy(quarterTurns = (quarterTurns + quarters).mod(TURNS))

    /**
     * This rotation with its straightening set outright, as the slider sets it.
     *
     * @param angle the straightening wanted, clamped to [MAX_STRAIGHTEN] either way.
     * @return the straightened rotation.
     */
    fun straightenedTo(angle: Float): CropTurn = copy(straighten = angle.coerceIn(-MAX_STRAIGHTEN, MAX_STRAIGHTEN))

    /**
     * This split when it still describes [reported], otherwise the split nearest to it.
     *
     * The cropper can change its angle without the controls — a reset from its accessibility actions puts it back to
     * zero — so the controls follow what it reports rather than trusting their own memory.
     *
     * @param reported the cropper's clockwise rotation, in degrees, in any range.
     * @return the split to show.
     */
    fun following(reported: Float): CropTurn {
        if (sameAngle(degrees, reported)) {
            return this
        }
        val nearest = (reported / QUARTER_TURN).roundToInt()

        return CropTurn(nearest.mod(TURNS), reported - nearest * QUARTER_TURN)
    }

    companion object {

        /**
         * How far the slider straightens either way.
         *
         * Half a quarter turn: past it the quarter-turn buttons are the shorter way round.
         */
        const val MAX_STRAIGHTEN: Float = 45f

        private const val QUARTER_TURN = 90f

        private const val FULL_TURN = 360f

        private const val TURNS = 4

        /** Angles closer than this are one angle; the cropper stores its own as a float. */
        private const val SAME_ANGLE = 0.01f

        private fun sameAngle(first: Float, second: Float): Boolean {
            val apart = abs(first - second).mod(FULL_TURN)

            return min(apart, FULL_TURN - apart) < SAME_ANGLE
        }
    }
}
