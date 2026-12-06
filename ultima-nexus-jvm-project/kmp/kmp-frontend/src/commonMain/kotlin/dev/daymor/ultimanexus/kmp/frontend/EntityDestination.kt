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

package dev.daymor.ultimanexus.kmp.frontend

/**
 * Marks a generated navigation destination.
 *
 * The destinations themselves are generated **per entity** — `TicketRoutes.List`, `TicketRoutes.Detail(id)`,
 * `TicketRoutes.Form(id)` — rather than declared once here, because the navigation library's type-safe routing keys a
 * destination by its *type*. A single shared `List` object would make every entity's list screen the same destination,
 * so two entities could never both be in one graph.
 *
 * Generated destinations are `@Serializable`: type-safe routes are built on kotlinx-serialization, so a destination is
 * navigated to by passing the object itself and a renamed field becomes a compile error rather than a route that
 * silently stops matching.
 *
 * This interface exists so a hand-written screen can accept "any generated destination" without naming a specific
 * entity's routes.
 */
public interface EntityDestination
