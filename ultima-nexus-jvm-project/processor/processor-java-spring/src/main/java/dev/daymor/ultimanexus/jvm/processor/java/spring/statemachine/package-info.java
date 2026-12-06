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
 * Spring code generators for the lifecycle state-machine surface — the
 * {@code {Entity}Transitions} transition-table bean, the guarded-transition
 * use-case weave, and the {@code GET /{id}/transitions} controller weave.
 *
 * <p>
 * These generators consume the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor}
 * resolved from {@code @StateMachine} / {@code @Transition} and emit Spring
 * artefacts over the framework-neutral
 * {@code dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionTable}
 * engine, so the same descriptor drives REST, messaging, and reactive
 * transports.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import org.jspecify.annotations.NullMarked;
