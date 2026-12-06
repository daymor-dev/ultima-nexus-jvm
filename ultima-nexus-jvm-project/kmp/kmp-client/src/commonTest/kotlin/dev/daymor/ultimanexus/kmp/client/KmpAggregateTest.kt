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

package dev.daymor.ultimanexus.kmp.client

import dev.daymor.ultimanexus.kmp.client.generated.PlayAggregateField
import dev.daymor.ultimanexus.kmp.client.generated.PlayGroupField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Tests the aggregate request and row contract: what a projection puts on the wire, which requests are refused before
 * anything is sent, and how a row's values are read back.
 */
class KmpAggregateTest {

    private val plays = KmpAggregateProjection.count()

    private val lastPlayed = KmpAggregateProjection.max(PlayAggregateField.PLAYED_AT)

    private val query = KmpAggregateQuery(listOf(plays, lastPlayed), listOf(PlayGroupField.TRACK))

    private fun row(vararg values: Pair<String, Any?>): KmpAggregateRow =
        KmpAggregateRow(
            JsonObject(
                values.associate { (key, value) ->
                    key to
                        when (value) {
                            null -> JsonNull
                            is Number -> JsonPrimitive(value)
                            else -> JsonPrimitive(value.toString())
                        }
                }
            ),
            query.keys,
        )

    @Test
    fun shouldWriteEachProjectionInTheServersGrammar() {
        assertEquals("count()", plays.wireValue)
        assertEquals("playedAt.max()", lastPlayed.wireValue)
        assertEquals(
            "total:playedAt.sum()",
            KmpAggregateProjection.sum(PlayAggregateField.PLAYED_AT, "total").wireValue,
        )
    }

    @Test
    fun shouldDeriveTheKeyTheServerAnswersUnder() {
        assertEquals("count", plays.responseKey)
        assertEquals("playedAt_max", lastPlayed.responseKey)
        assertEquals("playedAt_count", KmpAggregateProjection.count(PlayAggregateField.PLAYED_AT).responseKey)
        assertEquals("plays", KmpAggregateProjection.count("plays").responseKey)
    }

    @Test
    fun shouldSendEveryProjectionAndGroupAsARepeatedParameter() {
        assertEquals(
            listOf("aggregate" to "count()", "aggregate" to "playedAt.max()", "groupBy" to "track"),
            query.parameters,
        )
    }

    @Test
    fun shouldRefuseAnAliasTheServerWouldReject() {
        assertFailsWith<IllegalArgumentException> { KmpAggregateProjection.count("two words") }
    }

    @Test
    fun shouldRefuseAFunctionOtherThanCountWithoutAField() {
        assertFailsWith<IllegalArgumentException> {
            KmpAggregateProjection<PlayAggregateField>(KmpAggregateFunction.SUM, null)
        }
    }

    @Test
    fun shouldRefuseARequestWithoutProjectionBeforeSendingIt() {
        assertFailsWith<IllegalArgumentException> { KmpAggregateQuery(emptyList()) }
    }

    @Test
    fun shouldRefuseTwoColumnsThatWouldShareAKey() {
        assertFailsWith<IllegalArgumentException> { KmpAggregateQuery(listOf(plays, KmpAggregateProjection.count())) }
        assertFailsWith<IllegalArgumentException> {
            KmpAggregateQuery(listOf(KmpAggregateProjection.count("track")), listOf(PlayGroupField.TRACK))
        }
    }

    @Test
    fun shouldReadTheGroupAndTheProjectionsByTheHandlesThatAskedForThem() {
        val row = row("track" to "so-what", "count" to 3, "playedAt_max" to 1_760_000_000_000L)

        assertEquals("so-what", row.group(PlayGroupField.TRACK))
        assertEquals(3L, row.long(plays))
        assertEquals(1_760_000_000_000L, row.long(lastPlayed))
        assertEquals("3", row.text(plays))
    }

    @Test
    fun shouldReadAWholeNumberAnsweredAsADecimal() {
        assertEquals(12L, row("count" to 12.0).long(plays))
    }

    @Test
    fun shouldRefuseToReadAFractionAsAWholeNumber() {
        assertFailsWith<KmpClientException> { row("count" to 12.5).long(plays) }
    }

    @Test
    fun shouldReadAnAverageAsADecimal() {
        assertEquals(12.5, row("count" to 12.5).double(plays))
    }

    @Test
    fun shouldReadANullOrOmittedValueAsNull() {
        assertNull(row("playedAt_max" to null).long(lastPlayed))
        assertNull(row().long(lastPlayed))
        assertNull(row().group(PlayGroupField.TRACK))
    }

    @Test
    fun shouldRefuseToReadAColumnTheRequestDidNotAskFor() {
        val total = KmpAggregateProjection.sum(PlayAggregateField.PLAYED_AT)

        assertFailsWith<IllegalArgumentException> { row("playedAt_sum" to 4).long(total) }
    }
}
