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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.resilience;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * An unbounded ledger entry, present so the example shows both sides of
 * the bound.
 *
 * <p>
 * Its endpoints keep answering while the bounded stack is shedding,
 * which is what makes a {@code 503} on a reservation attributable to
 * that entity's policy rather than to an application that has run out of
 * threads altogether.
 * </p>
 *
 * @param  id    the identifier, assigned on create.
 * @param  entry the ledger entry's description.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateTests
@PersistJpa
public record Ledger(@Nullable UUID id, String entry) {

    // The generator emits the entity, DTOs, repository, service and controller
}
