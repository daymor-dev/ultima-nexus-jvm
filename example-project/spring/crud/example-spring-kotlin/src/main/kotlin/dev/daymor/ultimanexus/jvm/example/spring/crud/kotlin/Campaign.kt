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

package dev.daymor.ultimanexus.jvm.example.spring.crud.kotlin

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests
import dev.daymor.ultimanexus.jvm.annotation.Secured
import jakarta.validation.constraints.NotBlank
import java.util.UUID

/**
 * Campaign entity written in Kotlin, showing that a Kotlin declaration drives
 * the DTO and authorization surfaces as well as the CRUD stack.
 *
 * Where [Voucher] keeps the entity itself on the wire, this one splits the
 * request and response contracts: the framework generates a `CampaignRequest`,
 * a `CampaignResponse`, a `CampaignPatchRequest`, and the mappers between them
 * and the domain type. `@Secured` additionally contributes the per-verb
 * authorization rules to the security filter chain, so reads and writes carry
 * different role requirements.
 *
 * @property id      The unique identifier.
 * @property name    The campaign name (non-nullable).
 * @property budget  The campaign budget.
 * @property running Whether the campaign is currently running.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SPLIT)
@GenerateStack
@GenerateTests
@Secured(readRoles = ["USER"], writeRoles = ["ADMIN"])
data class Campaign(
    val id: UUID?,
    @get:NotBlank val name: String,
    val budget: Double,
    val running: Boolean,
)
