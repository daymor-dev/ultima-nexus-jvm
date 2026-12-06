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

/** Verifies the placeholder syntax a message shares with the server's `MessageFormat`. */
class MessageTemplateTest {

    @Test
    fun shouldFillPlaceholdersByPosition() {
        assertEquals("Show 3 results for jazz", MessageTemplate.format("Show {0} results for {1}", 3, "jazz"))
    }

    @Test
    fun shouldFillTheSameArgumentTwiceAndOutOfOrder() {
        assertEquals("b a b", MessageTemplate.format("{1} {0} {1}", "a", "b"))
    }

    @Test
    fun shouldReadADoubledApostropheAsOne() {
        assertEquals("l'ajout de 2", MessageTemplate.format("l''ajout de {0}", 2))
    }

    @Test
    fun shouldTreatTextBetweenApostrophesAsLiteral() {
        assertEquals("{0} is a placeholder", MessageTemplate.format("'{0}' is a placeholder", "x"))
    }

    @Test
    fun shouldLeaveAPlaceholderWithoutAnArgumentAsWritten() {
        assertEquals("Hello {1}", MessageTemplate.format("Hello {1}", "x"))
        assertEquals("Hello {0}", MessageTemplate.format("Hello {0}"))
    }

    @Test
    fun shouldNotFailOnAnUnclosedOrTypedBrace() {
        assertEquals("a {", MessageTemplate.format("a {"))
        assertEquals("{0,number}", MessageTemplate.format("{0,number}", 5))
    }

    @Test
    fun shouldWriteNullAsNull() {
        assertEquals("value: null", MessageTemplate.format("value: {0}", null))
    }

    @Test
    fun shouldReturnAMessageWithoutPlaceholdersUnchanged() {
        assertEquals("Nothing here yet.", MessageTemplate.format("Nothing here yet."))
    }
}
