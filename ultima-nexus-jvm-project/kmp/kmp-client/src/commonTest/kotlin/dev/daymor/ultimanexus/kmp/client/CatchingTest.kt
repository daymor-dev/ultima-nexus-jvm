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
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/**
 * Cancellation must pass through [catchingNonCancellation]; every other failure becomes `null`.
 *
 * The distinction is the whole reason the function exists: a `runCatching` that also caught cancellation lets a
 * cancelled coroutine carry on as if the failure were an ordinary one.
 */
class CatchingTest {

    @Test
    fun aResultPassesThrough() {
        assertEquals(7, catchingNonCancellation { 7 })
    }

    @Test
    fun anOrdinaryFailureBecomesNull() {
        assertNull(catchingNonCancellation<Int> { error("boom") })
    }

    @Test
    fun aClientFailureBecomesNull() {
        assertNull(catchingNonCancellation<Int> { throw KmpClientException("down") })
    }

    @Test
    fun cancellationIsRethrownRatherThanSwallowed() {
        assertFailsWith<CancellationException> { catchingNonCancellation<Int> { throw CancellationException("stop") } }
    }

    @Test
    fun aCancelledCoroutineDoesNotContinueWithTheFallback() = runTest {
        val started = CompletableDeferred<Unit>()
        var continued = false

        val job = launch {
            catchingNonCancellation {
                started.complete(Unit)
                delay(Long.MAX_VALUE)
            }
            continued = true
        }
        started.await()
        job.cancel()
        job.join()

        assertEquals(false, continued, "the cancelled coroutine must not run on after the catch")
    }
}
