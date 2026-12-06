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

/**
 * One server-sent event, as the `text/event-stream` wire format delivers it.
 *
 * @property id the event id the server last gave, or `null` when it has given none. As the specification defines, an id
 *   persists: an event that names none carries the id of the last one that did.
 * @property event the event name, `message` when the server named none.
 * @property data the data lines joined by a line feed.
 */
public data class KmpSseEvent(val id: String?, val event: String, val data: String)

/**
 * Reads the `text/event-stream` wire format from arbitrary byte chunks.
 *
 * Implements the parsing rules of the WHATWG server-sent events specification: lines end in a line feed, a carriage
 * return or both, a blank line ends an event, a line starting with a colon is a comment, `data` lines of one event are
 * joined by a line feed, and `id`, `event` and `retry` are read as fields. Multi-byte characters split across chunks
 * are decoded correctly, because lines are cut at the byte level and decoded whole. An event cut off by the end of the
 * stream is discarded, never delivered half.
 *
 * Stateful and not thread-safe: use one parser per connection.
 *
 * ```kotlin
 * val parser = KmpSseParser()
 * val events = parser.accept(buffer, read)
 * ```
 */
public class KmpSseParser {

    private var line = ByteArray(INITIAL_LINE_BYTES)
    private var lineLength = 0
    private var skipLineFeed = false
    private var firstLine = true
    private var lastId: String? = null
    private var name: String? = null
    private val data = StringBuilder()
    private var hasData = false

    /**
     * The reconnection time the server asked for in a `retry` field, in milliseconds, or `null` when it asked for none.
     */
    public var retryMillis: Long? = null
        private set

    /**
     * Feeds the next bytes and returns the events they complete.
     *
     * @param bytes the buffer the bytes were read into.
     * @param count how many bytes of it are valid.
     * @return the events completed by these bytes, in order.
     */
    public fun accept(bytes: ByteArray, count: Int = bytes.size): List<KmpSseEvent> {
        var events: MutableList<KmpSseEvent>? = null
        for (index in 0 until count) {
            val byte = bytes[index]
            if (skipLineFeed) {
                skipLineFeed = false
                if (byte == LINE_FEED) {
                    continue
                }
            }
            if (byte == LINE_FEED || byte == CARRIAGE_RETURN) {
                skipLineFeed = byte == CARRIAGE_RETURN
                val event = endOfLine()
                if (event != null) {
                    (events ?: mutableListOf<KmpSseEvent>().also { events = it }) += event
                }
            } else {
                append(byte)
            }
        }

        return events.orEmpty()
    }

    private fun append(byte: Byte) {
        if (lineLength == line.size) {
            line = line.copyOf(line.size * 2)
        }
        line[lineLength++] = byte
    }

    private fun endOfLine(): KmpSseEvent? {
        var text = line.decodeToString(0, lineLength)
        lineLength = 0
        if (firstLine) {
            firstLine = false
            text = text.removePrefix(BYTE_ORDER_MARK)
        }

        return when {
            text.isEmpty() -> dispatch()
            text.startsWith(':') -> null
            else -> {
                field(text)
                null
            }
        }
    }

    private fun field(text: String) {
        val colon = text.indexOf(':')
        val field = if (colon < 0) text else text.substring(0, colon)
        val value = if (colon < 0) "" else text.substring(colon + 1).removePrefix(" ")
        when (field) {
            "id" -> if ('\u0000' !in value) lastId = value
            "event" -> name = value
            "data" -> {
                data.append(value).append('\n')
                hasData = true
            }
            "retry" -> if (value.isNotEmpty() && value.all { it in '0'..'9' }) retryMillis = value.toLongOrNull()
        }
    }

    private fun dispatch(): KmpSseEvent? {
        val event =
            if (hasData) KmpSseEvent(lastId, name?.takeIf { it.isNotEmpty() } ?: "message", data.toString().dropLast(1))
            else null
        name = null
        data.clear()
        hasData = false

        return event
    }

    private companion object {
        const val INITIAL_LINE_BYTES = 256
        const val LINE_FEED: Byte = '\n'.code.toByte()
        const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
        const val BYTE_ORDER_MARK = "﻿"
    }
}
