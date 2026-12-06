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

package dev.daymor.ultimanexus.kmp.client.generated

import kotlinx.serialization.Serializable

/**
 * The body type the checked-in generated client of an aggregated entity is typed against.
 *
 * Stands in for the model a real build emits into the multiplatform module beside the client, so [PlayClient] compiles
 * exactly as it would in a consumer's build.
 *
 * @property id the entity identifier, as it travels on the wire.
 * @property track the track that was played.
 * @property playedAt when it was played, in epoch milliseconds.
 */
@Serializable
public data class PlayEntity(val id: String? = null, val track: String? = null, val playedAt: Long? = null)
