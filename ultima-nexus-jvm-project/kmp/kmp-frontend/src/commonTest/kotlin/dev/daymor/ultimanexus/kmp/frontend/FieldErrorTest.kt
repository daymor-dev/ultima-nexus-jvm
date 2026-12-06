/*
 * Copyright (C) 2025 daymor.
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

/**
 * Tests for [FieldError.message].
 *
 * The sentence travels on the error itself so a hand-written form cannot word it differently from the generated one;
 * these pin that every error has its own sentence.
 */
class FieldErrorTest {

    @Test
    fun wordsEveryErrorWithItsOwnSentence() {
        val sentences = FieldError.entries.map { it.message }

        assertEquals(sentences.size, sentences.toSet().size, "two errors must not read as the same problem")
    }

    @Test
    fun wordsARequiredFieldAsRequired() {
        assertEquals(UiText.INVALID_REQUIRED, FieldError.REQUIRED.message)
    }
}
