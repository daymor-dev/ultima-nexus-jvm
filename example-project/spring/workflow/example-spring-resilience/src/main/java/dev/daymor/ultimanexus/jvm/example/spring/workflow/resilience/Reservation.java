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
import dev.daymor.ultimanexus.jvm.annotation.Resilience;

/**
 * A reservation whose whole service surface is bounded by the
 * {@code checkout} policy.
 *
 * <p>
 * The bound is applied at the service, not at a controller, so every
 * transport that reaches this entity shares one budget: a REST call, a
 * consumed message and a scheduled job all draw from the same permits
 * rather than each enforcing a private limit. Callers that arrive while
 * the bound is fully held wait for the configured acquire timeout and
 * are then shed with {@code 503} and a {@code Retry-After} header rather
 * than queueing without bound behind a saturated database.
 * </p>
 *
 * @param  id    the identifier, assigned on create.
 * @param  code  the reservation's business code.
 * @param  guest the guest the reservation is held for.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateTests
@PersistJpa
@Resilience(policy = "checkout")
public record Reservation(@Nullable UUID id, String code, String guest) {

    // The generator emits the entity, DTOs, repository, service and controller
}
