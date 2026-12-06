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

package dev.daymor.ultimanexus.kmp.client

import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the `text/event-stream` parser against the rules of the server-sent events specification. */
class KmpSseParserTest {

    private fun parse(vararg chunks: String): List<KmpSseEvent> {
        val parser = KmpSseParser()

        return chunks.flatMap { chunk ->
            val bytes = chunk.encodeToByteArray()
            parser.accept(bytes, bytes.size)
        }
    }

    @Test
    fun shouldReadIdEventAndDataOfOneEvent() {
        assertEquals(
            listOf(KmpSseEvent("42", "updated", "{\"a\":1}")),
            parse("id:42\nevent:updated\ndata:{\"a\":1}\n\n"),
        )
    }

    @Test
    fun shouldNameAnEventWithoutNameMessage() {
        assertEquals("message", parse("data: hi\n\n").single().event)
    }

    @Test
    fun shouldStripOnlyOneLeadingSpaceOfAValue() {
        assertEquals(" two", parse("data:  two\n\n").single().data)
    }

    @Test
    fun shouldJoinMultiLineDataWithALineFeed() {
        assertEquals("one\ntwo\n\nfour", parse("data: one\ndata: two\ndata\ndata: four\n\n").single().data)
    }

    @Test
    fun shouldReadCarriageReturnLineFeedAndBareCarriageReturnLines() {
        assertEquals(listOf("a", "b"), parse("data: a\r\n\r\ndata: b\r\r").map { it.data })
    }

    @Test
    fun shouldNotCountACarriageReturnLineFeedSplitAcrossChunksAsTwoLines() {
        assertEquals(listOf("a"), parse("data: a\r", "\n\r", "\n").map { it.data })
    }

    @Test
    fun shouldIgnoreCommentsAndUnknownFields() {
        assertEquals(listOf("x"), parse(": keep-alive\nfoo: bar\ndata: x\n\n").map { it.data })
    }

    @Test
    fun shouldCarryTheLastIdOverToEventsThatNameNone() {
        assertEquals(listOf("7", "7"), parse("id: 7\ndata: a\n\ndata: b\n\n").map { it.id })
    }

    @Test
    fun shouldNotDispatchAnEventWithoutData() {
        assertEquals(emptyList(), parse("event: ping\n\n"))
    }

    @Test
    fun shouldNotLetTheEventNameOfOneEventLeakIntoTheNext() {
        assertEquals(listOf("created", "message"), parse("event: created\ndata: a\n\ndata: b\n\n").map { it.event })
    }

    @Test
    fun shouldAssembleAnEventFromChunksCutAnywhere() {
        val wire = "id: 1\nevent: created\ndata: {\"name\":\"café 日本\"}\n\n".encodeToByteArray()
        val parser = KmpSseParser()
        val events = wire.flatMap { byte -> parser.accept(byteArrayOf(byte), 1) }

        assertEquals("{\"name\":\"café 日本\"}", events.single().data)
    }

    @Test
    fun shouldDiscardAnEventTheStreamEndedInTheMiddleOf() {
        assertEquals(emptyList(), parse("id: 1\ndata: half"))
    }

    @Test
    fun shouldIgnoreAnIdContainingNul() {
        assertEquals(null, parse("id: a\u0000b\ndata: x\n\n").single().id)
    }

    @Test
    fun shouldReadTheRetryHintAndIgnoreANonNumericOne() {
        val parser = KmpSseParser()
        parser.accept("retry: 2500\n\n".encodeToByteArray())
        assertEquals(2500L, parser.retryMillis)
        parser.accept("retry: soon\n\n".encodeToByteArray())
        assertEquals(2500L, parser.retryMillis)
    }

    @Test
    fun shouldDropAByteOrderMarkAtTheStart() {
        assertEquals("a", parse("﻿data: a\n\n").single().data)
    }
}
