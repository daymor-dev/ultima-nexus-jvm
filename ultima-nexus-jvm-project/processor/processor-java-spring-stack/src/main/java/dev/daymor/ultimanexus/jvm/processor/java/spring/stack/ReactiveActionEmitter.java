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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ReactiveActionControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ReactivePlainActionUseCaseGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ReactiveActionUseCaseGenerator;

/**
 * Emits the reactive ({@code @PersistR2dbc}) business-action stack: the
 * {@code {Entity}ActionMapper} bridge, one reactive use case per action and,
 * when the entity exposes a reactive REST input, the controller serving the
 * actions no transition backs.
 *
 * <p>
 * A method-backed {@code @Transition} keeps its guarded use case and is served
 * by the transitions controller; every other action gets the plain reactive
 * use case of its shape and an endpoint on the action controller, on the same
 * route the blocking stack serves it on.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveActionEmitter(metadata, "proc.Name").append(sink, metadata.adapterPlan());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactivePlainActionUseCaseGenerator
 * @see    ReactiveActionControllerGenerator
 * @since  0.9.0
 */
final class ReactiveActionEmitter {

    /** The entity metadata shared by every reactive action generator. */
    private final EntityMetadata metadata;

    /** Canonical processor name forwarded to each generator. */
    private final String processorName;

    /**
     * Creates a reactive action emitter for one entity.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name.
     */
    ReactiveActionEmitter(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Appends the action mapper, the use case of every action and the controller of the plain ones.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    void append(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        final ActionNaming naming = new ActionNaming(metadata);
        final List<ActionDescriptor> plain = new ArrayList<>();
        sink.add(new ActionBridgeMapperGenerator(metadata, processorName).generate());

        for (final ActionDescriptor action: metadata.actions().actions()) {

            final TransitionDescriptor transition = transitionFor(action);

            if (transition == null) {

                plain.add(action);
                sink.add(new ReactivePlainActionUseCaseGenerator(metadata, action, naming, processorName).generate());
            } else {

                sink.add(new ReactiveActionUseCaseGenerator(metadata, action, transition, processorName).generate());
            }
        }

        if (!plain.isEmpty() && adapterPlan.hasReactiveRestInput()) {

            sink.add(new ReactiveActionControllerGenerator(metadata, plain, naming, processorName).generate());
        }
    }

    private @Nullable TransitionDescriptor transitionFor(final ActionDescriptor action) {

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (action.methodName().equals(transition.methodName())) {

                return transition;
            }
        }
        return null;
    }
}
