/*
 * Copyright (C) 2026 daymor.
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
 * A focused example of business actions and scheduled work on the reactive stack.
 *
 * <p>
 * A playlist carries one action of each shape — a self-mutation, a query, a
 * static factory, a static query and a bulk sweep — all served on the same routes the
 * blocking stack serves them on, and the bulk sweep also fires on a schedule. Every
 * use case answers a publisher: nothing blocks a thread, and the scheduled run ends
 * when the sweep's publisher completes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import org.jspecify.annotations.NullMarked;
