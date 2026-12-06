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

/**
 * Focused annotation-driven example demonstrating a live-updating generated
 * frontend.
 *
 * <p>
 * A single {@code @GenerateFrontend(live = true)} entity, backed by its own
 * in-process service and exposing a change feed with {@code @ExposeStream}, shows
 * the generated Vaadin and htmx CRUD views refreshing the instant a change
 * commits — over Vaadin server push and the htmx Server-Sent Events extension
 * respectively — in the mono-repo topology, in isolation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.frontend.live;

import org.jspecify.annotations.NullMarked;
