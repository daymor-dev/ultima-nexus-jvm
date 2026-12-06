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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencegroup;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * Parcel entity persisted through JPA, alongside a jOOQ-backed entity.
 *
 * <p>
 * {@link PersistJpa} keeps this entity on the JPA/Hibernate output
 * adapter while the sibling {@code Depot} uses jOOQ in the same
 * application, and {@link GenerateMigration} emits its table's schema. It
 * shows the JPA and jOOQ persistence backends coexisting behind the same
 * neutral output port, each with its own generated migration.
 * </p>
 *
 * {@snippet :
 *
 * Parcel parcel = new Parcel(null, "PN-8842");
 * }
 *
 * @param  id       The unique identifier.
 * @param  tracking The parcel tracking code.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@GenerateMigration
@GenerateTests
public record Parcel(@Nullable UUID id, String tracking) {

}
