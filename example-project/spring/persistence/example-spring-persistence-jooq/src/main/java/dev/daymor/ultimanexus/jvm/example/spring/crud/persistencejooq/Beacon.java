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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;

/**
 * A navigation beacon, persisted through jOOQ with the <strong>default</strong>
 * DTO mode.
 *
 * <p>
 * Every other entity here sets {@code @GenerateDto(mode = NONE)}, which
 * collapses the domain model and the persisted entity into one type. This one
 * deliberately does not: with DTOs on, the generated service is typed on the
 * model while the jOOQ executor maps table rows onto the entity, so the
 * generated output adapter has to bridge the two through the entity mapper the
 * way the JPA adapter does. That combination is the archetype default a
 * consumer gets without asking, and it does not compile unless the jOOQ adapter
 * carries the split — so this entity exists to keep it compiling.
 * </p>
 *
 * {@snippet :
 *
 * Beacon beacon = new Beacon(null, "dover-light");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The beacon name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@PersistJooq
@GenerateMigration
@GenerateTests
public record Beacon(@Nullable UUID id, String name) {

}
