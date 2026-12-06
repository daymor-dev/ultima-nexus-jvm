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
 * Reactive implementation of the saga coordinator.
 *
 * <p>
 * A saga spends most of its life waiting on other services, which is
 * exactly the work a reactive stack does without holding a thread per
 * transaction. This package runs the whole saga — every step and every
 * compensation — inside the reactive chain, while keeping the ordering,
 * pivot, and durable-log guarantees identical to the blocking
 * coordinator.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.saga.reactive;

import org.jspecify.annotations.NullMarked;
