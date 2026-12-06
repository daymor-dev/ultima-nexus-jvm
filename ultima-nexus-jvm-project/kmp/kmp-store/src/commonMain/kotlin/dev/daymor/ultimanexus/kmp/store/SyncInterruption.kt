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

/**
 * Raised when a synchronisation step could not reach the server.
 *
 * The engine reports any failure as state rather than letting it escape — on a device an exception escaping a state
 * holder's scope is a crash — so this type is not what makes a failure survivable. Its job is the message: a transport
 * failure adapted here carries what the transport knew, phrased for the screen that will show it, where a raw engine
 * exception would surface as whatever its library put in [Throwable.message].
 *
 * Adapting a transport failure into this type is the caller's job, and the generated store does it at the one place it
 * calls the client, keeping the original failure as the cause so a stack trace still reaches a log.
 *
 * ```kotlin
 * try {
 *     client.save(value)
 * } catch (failure: KmpClientException) {
 *     throw SyncInterruption(failure.message, failure)
 * }
 * ```
 *
 * @param message what stopped the step, and what the caller can do about it.
 * @param cause the failure being adapted, kept for the stack trace.
 */
public class SyncInterruption(message: String?, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * Raised by a push step to say a queued write cannot be sent yet, without it having failed.
 *
 * The engine postpones the write: it stays queued, no attempt is counted against it and the cycle does not report a
 * failure. The case is a write that references a row created offline whose own create is still waiting to be pushed; it
 * is sent in a later cycle, once the create went through.
 *
 * @param message why the write has to wait.
 */
public class SyncDeferred(message: String) : RuntimeException(message)
