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

import kotlinx.coroutines.CancellationException

/**
 * Runs [block], returning `null` when it fails -- but never swallowing cancellation.
 *
 * `runCatching` catches `Throwable`, and in a coroutine that includes the [CancellationException] used to cancel it.
 * Catching it lets the continuation keep running after its scope is gone: a cancelled batch goes on to write its
 * half-finished result into a cache, and a cancelled sign-in is reported as "server unreachable" -- a wrong answer
 * about a request that was simply abandoned.
 *
 * Structured concurrency requires cancellation to propagate, so it is rethrown before anything else is considered.
 * Every other failure is a real one, and the caller answers it with a fallback. A caller that needs the failure itself
 * (to classify or to log it) catches it explicitly instead; this is for "use the value, or fall back".
 *
 * ```kotlin
 * val row = catchingNonCancellation { client.findById(id) } ?: return
 * ```
 *
 * @param block what to attempt; it may suspend, because the function is inline.
 * @return its result, or `null` when it failed for a reason other than cancellation.
 */
public inline fun <T> catchingNonCancellation(block: () -> T): T? =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (@Suppress("TooGenericExceptionCaught") failure: Throwable) {
        null
    }
