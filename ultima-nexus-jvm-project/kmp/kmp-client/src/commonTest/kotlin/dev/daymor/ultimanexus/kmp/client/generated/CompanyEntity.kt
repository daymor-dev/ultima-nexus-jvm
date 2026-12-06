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

package dev.daymor.ultimanexus.kmp.client.generated

import kotlinx.serialization.Serializable

/**
 * The response type the checked-in generated client is typed against.
 *
 * Stands in for the model a real build emits into the multiplatform module beside the client. Its only job is to give
 * [CompanyClient] a serializable type to decode, so the generated source compiles and runs exactly as it would in a
 * consumer's build.
 *
 * @property id the entity identifier, as it travels on the wire.
 * @property name the company name.
 */
@Serializable public data class CompanyEntity(val id: String? = null, val name: String? = null)
