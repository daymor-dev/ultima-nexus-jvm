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

import kotlinx.serialization.Serializable

/**
 * Where a background job stands, as the server reports it — the multiplatform mirror of the server's `JobStatus`.
 *
 * Answered by the read of an attachment derived in the background, such as `client.artworkBackdropDerivation(id)`: the
 * upload of the source is answered before the derived files exist, and this is how a client learns when they do.
 * Written by hand rather than generated for the same reason [KmpStoredFile] is: it is the same shape for every entity.
 *
 * [state] is one of `PENDING`, `RUNNING`, `SUCCEEDED`, `FAILED` or `CANCELLED`, kept as text so a client built against
 * this runtime still decodes a state a newer server adds. [isFinished] tells whether waiting longer can change
 * anything.
 *
 * ```kotlin
 * val status = client.artworkBackdropDerivation(recordingId)
 * if (status?.state == "SUCCEEDED") {
 *     client.downloadArtworkBackdropVariant(recordingId, "640.webp") { bytes -> cache(bytes) }
 * }
 * ```
 *
 * @property state where the job stands.
 * @property attempts how many times a worker has claimed it.
 * @property lastError why the last attempt failed, or `null` when none has.
 */
@Serializable
public data class KmpJobStatus(
    public val state: String,
    public val attempts: Int,
    public val lastError: String? = null,
) {

    /**
     * Whether the job has stopped for good: succeeded, failed after its last attempt, or cancelled.
     *
     * @return `true` when polling again cannot change the state.
     */
    public fun isFinished(): Boolean = state in FINISHED_STATES

    private companion object {

        /** The states a job never leaves. */
        private val FINISHED_STATES = setOf("SUCCEEDED", "FAILED", "CANCELLED")
    }
}
