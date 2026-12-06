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
import dev.daymor.ultimanexus.jvm.annotation.InheritanceStrategy
import java.time.Instant
import java.util.UUID

/**
 * Base shipment entity written in Kotlin, showing that a Kotlin declaration
 * takes part in JPA inheritance exactly as a Java record does.
 *
 * Uses `SINGLE_TABLE` inheritance: every subclass shares one `shipment` row,
 * distinguished by the `shipment_type` discriminator column. The generated
 * `ShipmentEntity` receives the matching `@Inheritance` and
 * `@DiscriminatorColumn`.
 *
 * @property id       The unique identifier.
 * @property tracking The carrier tracking code.
 * @property sentAt   The dispatch timestamp.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(
    entity = EntityConfig(
        inheritance = InheritanceConfig(
            strategy = InheritanceStrategy.SINGLE_TABLE,
            discriminatorColumn = "shipment_type",
        ),
    ),
)
@GenerateTests
data class Shipment(
    val id: UUID?,
    val tracking: String,
    val sentAt: Instant,
)
