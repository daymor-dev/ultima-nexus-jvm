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

package dev.daymor.ultimanexus.kmp.store

import dev.daymor.ultimanexus.kmp.client.KmpBulkError
import dev.daymor.ultimanexus.kmp.client.KmpBulkOutcome
import dev.daymor.ultimanexus.kmp.client.KmpBulkResult
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** How a bulk create's answer is read back as one outcome per queued change. */
class BatchOutcomeTest {

    private fun write(id: String) = PendingWrite(entity = "Row", id = id, kind = PendingWriteKind.SAVE)

    private fun created(index: Int, name: String?, serverId: String?) =
        KmpBulkOutcome(
            index = index,
            clientId = name,
            status = "CREATED",
            item = serverId?.let { JsonObject(mapOf("id" to JsonPrimitive(it))) },
        )

    private fun failed(index: Int, name: String?, status: Int, detail: String? = null) =
        KmpBulkOutcome(
            index = index,
            clientId = name,
            status = "FAILED",
            error = KmpBulkError(title = "Refused", status = status, detail = detail),
        )

    @Test
    fun shouldMatchOutcomesByTheNameTheChangeWasSentUnderNotByPosition() = runTest {
        val result = KmpBulkResult(outcomes = listOf(created(1, "b", "server-b"), created(0, "a", "server-a")))
        val seen = mutableMapOf<String, String?>()

        val outcomes = result.toBatchOutcomes(listOf(write("a"), write("b"))) { w, id -> seen[w.id] = id }

        assertEquals(listOf(BatchOutcome.Accepted, BatchOutcome.Accepted), outcomes)
        assertEquals(mapOf<String, String?>("a" to "server-a", "b" to "server-b"), seen)
    }

    @Test
    fun shouldReadByPositionWhenTheAnswerEchoesNoNames() = runTest {
        val result = KmpBulkResult(outcomes = listOf(created(0, null, "server-a"), created(1, null, "server-b")))
        val seen = mutableMapOf<String, String?>()

        result.toBatchOutcomes(listOf(write("a"), write("b"))) { w, id -> seen[w.id] = id }

        assertEquals(mapOf<String, String?>("a" to "server-a", "b" to "server-b"), seen)
    }

    @Test
    fun shouldRejectAChangeTheAnswerDoesNotMentionInsteadOfAssumingItWasTaken() = runTest {
        val result = KmpBulkResult(outcomes = listOf(created(0, "a", "server-a"), created(1, "other", "server-x")))

        val outcomes = result.toBatchOutcomes(listOf(write("a"), write("b"))) { _, _ -> }

        assertEquals(BatchOutcome.Accepted, outcomes[0])
        assertIs<BatchOutcome.Rejected>(outcomes[1])
    }

    @Test
    fun shouldRejectAFailedItemWithTheKindOfItsStatusAndTheServersExplanation() = runTest {
        val result =
            KmpBulkResult(
                outcomes = listOf(failed(0, "a", 422, "title is blank"), failed(1, "b", 403), failed(2, "c", 503))
            )

        val outcomes = result.toBatchOutcomes(listOf(write("a"), write("b"), write("c"))) { _, _ -> }

        val kinds = outcomes.map { (it as BatchOutcome.Rejected).failure.kind }
        assertEquals(listOf(KmpFailureKind.INVALID, KmpFailureKind.FORBIDDEN, KmpFailureKind.SERVER_ERROR), kinds)
        assertEquals("title is blank", (outcomes[0] as BatchOutcome.Rejected).failure.technicalDetail)
    }

    @Test
    fun shouldAcceptACreatedItemThatCarriesNoIdentity() = runTest {
        val result = KmpBulkResult(outcomes = listOf(created(0, "a", null)))
        var identity: String? = "unset"

        val outcomes = result.toBatchOutcomes(listOf(write("a"))) { _, id -> identity = id }

        assertEquals(listOf(BatchOutcome.Accepted), outcomes)
        assertEquals(null, identity, "the caller is told there is no identity to remember")
    }
}
