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
 * Vendor-neutral lifecycle state-machine metadata resolved from the
 * {@code @StateMachine} and {@code @Transition} annotations.
 *
 * <p>
 * The framework's generators read the resolved
 * {@link dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor}
 * to emit each entity's guarded transitions across every transport — the
 * REST sub-resources and {@code GET /{id}/transitions} list, the messaging
 * commands, the reactive peers, and the domain event published per
 * accepted transition. The metadata lives here, independent of any
 * persistence backend or web framework, so every transport tier reuses the
 * same {@link dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import org.jspecify.annotations.NullMarked;
