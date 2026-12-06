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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;

/**
 * Domain record driven by a reactive WebFlux REST surface whose writes are
 * published as domain events instead of persisted — a database-free
 * reactive producer.
 *
 * <p>
 * {@link ExposeReactiveRest} drives the write from a reactive
 * {@code POST}, and {@link ExposeReactiveMessaging} with an outbound
 * direction makes the generated reactive output adapter publish a domain
 * event through the reactive event-publication seam instead of persisting,
 * so the reactive core runs with no database. Identity is assigned in the
 * adapter on save, matching the distributed-systems practice of
 * application-generated identifiers.
 * </p>
 *
 * {@snippet :
 *
 * Pulse pulse = Pulse.builder().signal("heartbeat").build();
 * }
 *
 * @param  id     The unique identifier.
 * @param  signal The signal name (non-nullable).
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@ExposeReactiveMessaging(direction = "OUTBOUND")
public record Pulse(@Nullable UUID id, String signal) {}
