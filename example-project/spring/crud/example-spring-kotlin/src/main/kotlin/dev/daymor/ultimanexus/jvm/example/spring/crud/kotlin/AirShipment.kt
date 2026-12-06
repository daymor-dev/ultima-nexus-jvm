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

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests
import dev.daymor.ultimanexus.jvm.annotation.InheritanceConfig
import java.time.Instant
import java.util.UUID

/**
 * Air-freight shipment, inheriting the shared columns from [Shipment].
 *
 * The subclass redeclares the inherited properties so the Kotlin
 * `data class` stays constructible, and the generator keeps only the
 * subclass-specific ones on the child entity — `tracking` and `sentAt` are
 * mapped once, on the parent. `flightNumber` is nullable because rows of the
 * other channel share the table.
 *
 * @property id           The unique identifier.
 * @property tracking     The carrier tracking code (inherited).
 * @property sentAt       The dispatch timestamp (inherited).
 * @property flightNumber The flight carrying the shipment.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(
    entity = EntityConfig(
        inheritance = InheritanceConfig(
            discriminatorValue = "AIR",
            parent = Shipment::class,
        ),
    ),
)
@GenerateTests
data class AirShipment(
    val id: UUID?,
    val tracking: String?,
    val sentAt: Instant?,
    val flightNumber: String?,
)
