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
 * The data-subject contract a client reads and writes — the multiplatform mirrors of the server's `SubjectExport`,
 * `SubjectRef`, `SubjectRecord`, `ErasureRequest`, `ErasureReport`, `ErasedEntity` and `LegalHold`.
 *
 * Used by the access and erasure methods a generated client offers for an entity that holds personal data. Written by
 * hand rather than generated for the same reason [KmpStoredFile] is: they are the same shape for every entity. Instants
 * and the erasure strategy stay text so a client built against this runtime still decodes a value a newer server adds.
 *
 * ```kotlin
 * val report = client.eraseSubject(subjectId, KmpErasureRequest(strategy = "ANONYMIZE"))
 * val withheld = report?.withheld.orEmpty()
 * ```
 */

/**
 * The person whose data is read or erased.
 *
 * @property subjectType the kind of subject, such as `ACCOUNT`.
 * @property subjectId the subject's identifier.
 * @property tenant the tenant it belongs to, or `null`.
 */
@Serializable
public data class KmpSubjectRef(
    public val subjectType: String,
    public val subjectId: String,
    public val tenant: String? = null,
)

/**
 * One record held about a subject.
 *
 * @property entityType the entity it belongs to.
 * @property entityId the record's identifier as text.
 * @property values the disclosed field values, by field name, as the JSON the server wrote.
 */
@Serializable
public data class KmpSubjectRecord(
    public val entityType: String,
    public val entityId: String,
    public val values: Map<String, JsonElement> = emptyMap(),
)

/**
 * Everything held about a subject.
 *
 * @property subject who it is about.
 * @property generatedAt when it was assembled, as an ISO-8601 instant.
 * @property records the records found.
 */
@Serializable
public data class KmpSubjectExport(
    public val subject: KmpSubjectRef,
    public val generatedAt: String,
    public val records: List<KmpSubjectRecord> = emptyList(),
)

/**
 * What a caller asks for when it erases a subject.
 *
 * @property strategy `ANONYMIZE` or `HARD_DELETE`, or `null` for the server's default.
 */
@Serializable public data class KmpErasureRequest(public val strategy: String? = null)

/**
 * What an erasure did to one entity.
 *
 * @property entityType the entity.
 * @property rowCount how many rows were changed.
 * @property strategy the strategy applied.
 */
@Serializable
public data class KmpErasedEntity(public val entityType: String, public val rowCount: Long, public val strategy: String)

/**
 * Data the erasure kept, and why.
 *
 * @property entityType the entity that was kept.
 * @property reason why it could not be erased.
 * @property until when the hold ends, as an ISO-8601 instant, or `null` when it has no end.
 */
@Serializable
public data class KmpLegalHold(
    public val entityType: String,
    public val reason: String,
    public val until: String? = null,
)

/**
 * The outcome of erasing a subject.
 *
 * @property subject who was erased.
 * @property erasedAt when it was done, as an ISO-8601 instant.
 * @property erasedBy who asked for it, or `null`.
 * @property erased what was erased, per entity.
 * @property withheld what was kept under a legal hold.
 */
@Serializable
public data class KmpErasureReport(
    public val subject: KmpSubjectRef,
    public val erasedAt: String,
    public val erasedBy: String? = null,
    public val erased: List<KmpErasedEntity> = emptyList(),
    public val withheld: List<KmpLegalHold> = emptyList(),
)
