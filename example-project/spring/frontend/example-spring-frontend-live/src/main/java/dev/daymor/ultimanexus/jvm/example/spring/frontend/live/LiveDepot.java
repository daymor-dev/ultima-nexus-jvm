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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.live;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * Live-updating depot entity showcasing a generated frontend that refreshes the
 * instant a change commits.
 *
 * <p>
 * {@link GenerateStack} provides the backend, {@link ExposeStream} turns the
 * entity's committed {@link Events} into a change feed, and
 * {@link GenerateFrontend} with {@code live = true} makes the generated
 * mono-repo Vaadin and htmx list views subscribe to that feed: the Vaadin grid
 * reloads over server push and the htmx list reloads over the htmx Server-Sent
 * Events extension whenever a {@code LiveDepot} is created, updated, or deleted
 * anywhere in the application, with no polling. Both views bind to the in-process
 * service — backend, feed, and UI in one deployable.
 * </p>
 *
 * <p>
 * {@link History} additionally keeps a queryable audit trail, so the generated
 * frontend also renders a service-bound timeline of the entity's recorded
 * revisions on both renderers — the Vaadin route at
 * {@code /live-depots/{id}/history} and the htmx page under
 * {@code /ui/live-depots/{id}/history} — and the trail reloads over the same
 * live feed as a revision is recorded.
 * </p>
 *
 * {@snippet :
 *
 * LiveDepot depot = new LiveDepot(null, "north-hub");
 * }
 *
 * @param  id   the unique identifier, server-allocated on create.
 * @param  name the depot name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@PersistJpa
@Events
@ExposeStream
@History
@GenerateFrontend(live = true)
@GenerateTests
public record LiveDepot(@Nullable UUID id, @NotBlank String name) {}
