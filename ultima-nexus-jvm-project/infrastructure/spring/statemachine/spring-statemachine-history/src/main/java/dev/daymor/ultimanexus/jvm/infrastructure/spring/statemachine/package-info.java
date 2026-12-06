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
 * Relational implementation of the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort}
 * — appends one audit row per committed lifecycle transition to a shared
 * {@code transition_history} table via {@code JdbcTemplate}.
 *
 * <p>
 * This is the default backend the framework wires for
 * {@code @StateMachine(history = true)}; an application can substitute its
 * own {@code TransitionHistoryPort} bean to redirect the audit trail to a
 * different store.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine;

import org.jspecify.annotations.NullMarked;
