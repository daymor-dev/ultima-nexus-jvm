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
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Work submitted to an [OutlivingScope] must survive the screen that submitted it, and must stop when the host goes.
 *
 * The first is the defect the type exists for: a save that navigates away on success cancels its own upload if it runs
 * in the screen's scope.
 */
class OutlivingScopeTest {

    @Test
    fun submittedWorkSurvivesTheCancellationOfTheScopeThatSubmittedIt() = runTest {
        val outliving = OutlivingScope(Dispatchers.Default)
        val finished = CompletableDeferred<String>()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        val screen = launch {
            outliving.submit {
                started.complete(Unit)
                release.await()
                finished.complete("uploaded")
            }
            delay(Long.MAX_VALUE)
        }
        started.await()
        screen.cancelAndJoin()
        release.complete(Unit)

        assertEquals("uploaded", real { finished.await() })
        outliving.dispose()
    }

    @Test
    fun disposingTheHostCancelsWhatIsStillRunning() = runTest {
        val outliving = OutlivingScope(Dispatchers.Default)
        val started = CompletableDeferred<Unit>()

        val work =
            outliving.submit {
                started.complete(Unit)
                delay(Long.MAX_VALUE)
            }
        started.await()
        outliving.dispose()
        real { work.join() }

        assertTrue(work.isCancelled)
        assertFalse(outliving.isActive)
    }

    @Test
    fun workSubmittedAfterDisposalNeverRuns() = runTest {
        val outliving = OutlivingScope(Dispatchers.Default)
        outliving.dispose()
        var ran = false

        val work = outliving.submit { ran = true }
        real { work.join() }

        assertTrue(work.isCancelled)
        assertFalse(ran)
    }

    @Test
    fun oneFailingSubmissionDoesNotCancelAnother() = runTest {
        val failures = mutableListOf<Throwable>()
        val outliving = OutlivingScope(Dispatchers.Default) { failures += it }
        val release = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()

        outliving.submit {
            release.await()
            finished.complete(Unit)
        }
        real { outliving.submit { error("boom") }.join() }
        release.complete(Unit)

        real { finished.await() }
        assertEquals(listOf("boom"), failures.map { it.message })
        assertTrue(outliving.isActive, "a failed submission must not end the scope")
        outliving.dispose()
    }

    @Test
    fun cancellationOfOneSubmissionIsNotReportedAsAFailure() = runTest {
        val failures = mutableListOf<Throwable>()
        val outliving = OutlivingScope(Dispatchers.Default) { failures += it }
        val started = CompletableDeferred<Unit>()

        val work =
            outliving.submit {
                started.complete(Unit)
                delay(Long.MAX_VALUE)
            }
        started.await()
        work.cancelAndJoin()

        assertTrue(failures.isEmpty())
        outliving.dispose()
    }

    @Test
    fun disposingTwiceIsHarmless() {
        val outliving = OutlivingScope()

        outliving.dispose()
        outliving.dispose()

        assertFalse(outliving.isActive)
    }

    // The work runs on a real dispatcher, so the wait must be real time too: inside runTest a plain withTimeout is
    // virtual and would expire at once.
    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    private companion object {

        const val WAIT_MS = 10_000L
    }
}
