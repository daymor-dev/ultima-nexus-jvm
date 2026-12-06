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
 * Vendor-neutral state-machine contracts.
 *
 * <p>
 * Defines the framework-agnostic lifecycle surface the generated guarded
 * transitions are built on:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionTable}
 * (the immutable {@code (state, event) -> state} graph and the
 * deterministic engine that evaluates it) and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionResult}
 * (the accepted / rejected outcome carrier). No type here depends on
 * Spring or any concrete state-machine engine, so the same transition
 * graph drives every transport — REST, messaging, reactive — and a future
 * non-Spring base reuses it unchanged. Guards are pure entity predicates
 * the generated use case evaluates directly, so they carry no framework
 * type either.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

import org.jspecify.annotations.NullMarked;
