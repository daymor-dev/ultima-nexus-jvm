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

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Mints the identity a locally-created row is queued under.
 *
 * A row created with no connection needs an identity before the server can assign one — the queue is keyed by it, and
 * the screen has to be able to name the row it just made. A random UUID is the right answer because it needs no
 * coordination: two devices working offline cannot collide on one.
 *
 * The experimental opt-in is confined here on purpose. `Uuid.random` still requires
 * `@OptIn(ExperimentalUuidApi::class)` on Kotlin 2.3.20 — measured, not assumed — and generated code must not carry an
 * experimental opt-in it would then be stuck with in every file. Keeping it behind this function means the day the API
 * stabilises is a one-line change here, not a regeneration of every entity.
 *
 * ```kotlin
 * val id = newLocalId()
 *
 * repository.save(request, id)
 * ```
 *
 * @return a fresh identity, unique without coordinating with anything.
 */
@OptIn(ExperimentalUuidApi::class) public fun newLocalId(): String = Uuid.random().toString()
