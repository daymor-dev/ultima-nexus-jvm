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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ReactiveTransitionsControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ReactiveTypeTransitionUseCaseGenerator;

/**
 * Emits the reactive ({@code @PersistR2dbc}) lifecycle state-machine stack:
 * the reactive type-level transition use cases and the reactive transitions
 * controller. The method-backed transitions are use cases of actions and are
 * emitted by {@link ReactiveActionEmitter}.
 *
 * <p>
 * Extracted from {@link StackGenerators} so the reactive transition emission —
 * which mirrors the blocking branch but dispatches to the {@code Reactive*}
 * generators — lives in one cohesive place rather than inflating the bundle
 * record's complexity. The reactive guard, transition event, and history are
 * woven into the generated use cases over the reactive output ports.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveStateMachineEmitter(metadata, "proc.Name").appendTransitionStack(sink, adapterPlan);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveTypeTransitionUseCaseGenerator
 * @since  0.9.0
 */
final class ReactiveStateMachineEmitter {

    /** The entity metadata shared by every reactive transition generator. */
    private final EntityMetadata metadata;

    /** Canonical processor name forwarded to each generator. */
    private final String processorName;

    /**
     * Creates a reactive state-machine emitter for one entity.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name.
     */
    ReactiveStateMachineEmitter(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Appends the reactive type-level transition use cases and, when the
     * entity exposes a reactive REST input, the reactive transitions
     * controller driving every transition.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    void appendTransitionStack(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (!transition.hasMethod()) {

                sink.add(new ReactiveTypeTransitionUseCaseGenerator(metadata, transition, processorName).generate());
            }
        }

        if (adapterPlan.hasReactiveRestInput()) {

            sink.add(new ReactiveTransitionsControllerGenerator(metadata, processorName).generate());
        }
    }
}
