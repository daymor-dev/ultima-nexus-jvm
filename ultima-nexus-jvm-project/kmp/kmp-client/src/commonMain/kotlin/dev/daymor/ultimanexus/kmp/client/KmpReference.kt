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

import kotlinx.serialization.Serializable

/**
 * A related record, named by its identifier alone.
 *
 * What a generated body carries wherever the entity declares a relationship. On the wire a relationship is the related
 * record as an object — `{"album": {"id": "…"}}` is what a write sends and `{"album": {"id": "…", "title": "…"}}` is
 * what a read returns — so a body that typed it as a bare id string could neither be sent nor decoded. This type is
 * that object, reduced to the one member every side agrees on.
 *
 * The related record's own fields are deliberately not here. The related type is a JVM class the multiplatform compiler
 * never sees, and it has a Kotlin peer only when it is itself annotated for client generation, so naming it would make
 * a body compile for some entities and not others. A client that wants the related row calls the related client with
 * the id; on decode, the other members of the object are skipped because the client's JSON ignores unknown keys.
 *
 * ```kotlin
 * client.save(TrackRequest(title = "So What", album = KmpReference(albumId)))
 * ```
 *
 * @property id the related record's identifier, `null` only in a body that never set it.
 */
@Serializable public data class KmpReference(val id: String? = null)
