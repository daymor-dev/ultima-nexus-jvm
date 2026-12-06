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

package dev.daymor.ultimanexus.jvm.example.spring.transport.stream;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Live-order entity showcasing a live change feed in isolation.
 *
 * <p>
 * {@link ExposeStream} adds a {@code GET /live-orders/stream} endpoint
 * that a client subscribes to and receives a change event for every
 * create, update, and delete as it commits — a dashboard updates live
 * without polling. The feed rides the entity's domain events, so it is
 * paired with {@link Events}: a write produces the event the feed streams.
 * The default transport is Server-Sent Events — one-way, HTTP-native, and
 * auto-reconnecting.
 * </p>
 *
 * {@snippet :
 *
 * LiveOrder order = new LiveOrder(null, "ORD-001");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The order reference streamed to subscribers.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@Events
@ExposeStream
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record LiveOrder(@Nullable UUID id, String reference) {}
