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

package dev.daymor.ultimanexus.jvm.example.spring.performance;

import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A market sector a quote can be classified under, proving the reactive
 * stack serves a many-to-many association.
 *
 * <p>
 * The join table belongs to neither side, so the framework writes it
 * directly over the reactive {@code DatabaseClient} — Spring Data R2DBC
 * maps no association of its own.
 * </p>
 *
 * {@snippet :
 *
 * Sector sector = Sector.builder().name("Industrials").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The sector's display name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@Builder(toBuilder = true)
@GenerateDto
@GenerateStack
@ExposeReactiveRest
@GenerateTests
public record Sector(@Nullable UUID id, String name) implements Identifiable<UUID> {

}
