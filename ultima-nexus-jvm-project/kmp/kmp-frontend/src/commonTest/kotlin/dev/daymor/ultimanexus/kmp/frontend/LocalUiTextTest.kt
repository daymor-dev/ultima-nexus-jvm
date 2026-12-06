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

import dev.daymor.ultimanexus.kmp.client.KmpTextResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verifies the seam a generated screen translates through. */
class LocalUiTextTest {

    @Test
    fun shouldAnswerWithTheTranslationWhenTheResolverHasOne() {
        val resolver = KmpTextResolver { key, fallback ->
            if (key == UiText.SAVE.messageKey) "Enregistrer" else fallback
        }

        assertEquals("Enregistrer", resolver.resolve(UiText.SAVE))
    }

    @Test
    fun shouldFallBackToTheBuiltInEnglishWhenTheResolverHasNothing() {
        assertEquals("Save", KmpTextResolver.Identity.resolve(UiText.SAVE))
        assertEquals("Back", KmpTextResolver.Identity.resolve(UiText.BACK))
    }

    @Test
    fun shouldKeepEveryKeyDistinctSoNoWordShadowsAnother() {
        val keys = UiText.entries.map { it.messageKey }

        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun shouldNamespaceEveryKeyUnderTheFrameworkPrefix() {
        assertTrue(UiText.entries.all { it.messageKey.startsWith("ultima-nexus.ui.") })
    }

    @Test
    fun shouldCarryGeometryOnEveryIconSoNoneDrawsNothing() {
        // An ImageVector built with no path lays out and hit-tests while drawing nothing, which is
        // indistinguishable from a missing icon on a screenshot. Non-zero dimensions are the cheapest
        // falsifiable check that the builder actually received geometry.
        listOf(UiIcons.ArrowBack, UiIcons.Add).forEach { icon ->
            assertTrue(icon.defaultWidth.value > 0f)
            assertTrue(icon.defaultHeight.value > 0f)
            assertTrue(icon.viewportWidth > 0f)
        }
    }
}
