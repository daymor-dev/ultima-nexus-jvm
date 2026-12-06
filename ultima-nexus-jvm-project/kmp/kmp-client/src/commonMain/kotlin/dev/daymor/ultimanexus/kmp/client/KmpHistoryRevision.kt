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
import kotlinx.serialization.json.JsonElement

/**
 * One recorded revision of an entity, as the server's history endpoints answer it — the multiplatform mirror of the
 * server's `HistoryRevisionView`.
 *
 * Answered by `client.history(id)` and `client.historyAt(id, revision)` of an entity that exposes its history. Written
 * by hand rather than generated for the same reason [KmpJobStatus] is: it is the same shape for every entity.
 *
 * [kind] and [changedAt] stay text so a client built against this runtime still decodes a lifecycle change or a
 * timestamp format a newer server adds. [state] holds the field values the caller may see, by field name, as the JSON
 * the server wrote.
 *
 * ```kotlin
 * val revisions = client.history(teamId)
 * val created = revisions.firstOrNull { it.kind == "CREATED" }
 * ```
 *
 * @property entityType the audited entity's simple name.
 * @property entityId the audited entity's identifier as text.
 * @property revision the 1-based revision number.
 * @property kind the lifecycle change, such as `CREATED`, `UPDATED` or `DELETED`.
 * @property changedBy who made the change, or `null` when no principal was known.
 * @property changedAt when the change was committed, as an ISO-8601 instant.
 * @property state the recorded field values, by field name.
 */
@Serializable
public data class KmpHistoryRevision(
    public val entityType: String,
    public val entityId: String,
    public val revision: Long,
    public val kind: String,
    public val changedBy: String? = null,
    public val changedAt: String,
    public val state: Map<String, JsonElement> = emptyMap(),
)
