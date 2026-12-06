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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests
import dev.daymor.ultimanexus.jvm.annotation.Patch
import dev.daymor.ultimanexus.jvm.annotation.Queryable
import dev.daymor.ultimanexus.jvm.annotation.TestProfile
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import java.util.UUID

/**
 * Voucher entity written in Kotlin, showing that the framework generates its
 * full CRUD stack from a Kotlin `data class` exactly as it does from a Java
 * record.
 *
 * The generated code is Java; a Kotlin author consumes it transparently. The
 * filter surface is generated from the same declaration, so a Kotlin entity
 * gets querying and counting without any hand-written code, and its test
 * suites are generated too.
 *
 * `code` carries `@field:BusinessKey`, so the entity is also reachable by its
 * business key rather than only by id. A Kotlin property needs the `field:`
 * use-site target because the annotation applies to the backing field.
 *
 * @property id      The unique identifier.
 * @property code    The voucher code (non-nullable), and the business key.
 * @property percent The discount percentage (positive).
 * @property active  Whether the voucher is currently redeemable.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Patch
@GenerateTests(performance = true, profile = TestProfile(activeProfiles = ["test"]))
@Queryable(filterable = true, count = true, aggregate = true)
data class Voucher(
    val id: UUID?,
    @field:BusinessKey @get:NotBlank val code: String,
    @get:Positive val percent: Double,
    val active: Boolean,
)
