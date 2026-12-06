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

package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link StateMachineDescriptor} from the {@code @StateMachine}
 * annotation on a type, reading from a language-neutral source model.
 *
 * <p>
 * A transition may be declared on a method — in which case the method's own
 * name is the event unless {@code on} names one — or at the type level, where
 * naming the event is mandatory because there is no method to derive it from.
 * </p>
 *
 * {@snippet :
 *
 * StateMachineDescriptor machine = SourceStateMachineResolver.resolve(sourceType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    StateMachineDescriptor
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class SourceStateMachineResolver {

    /** The {@code @StateMachine} annotation FQN. */
    private static final String STATE_MACHINE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StateMachine";

    /** The {@code @Transition} annotation FQN. */
    private static final String TRANSITION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Transition";

    /** The {@code @Transitions} container annotation FQN. */
    private static final String TRANSITIONS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Transitions";

    /** The shared prefix of every diagnostic this resolver reports. */
    private static final String PREFIX = "@StateMachine entity '";

    /** The attribute naming the state-carrying component. */
    private static final String FIELD_ATTR = "field";

    /** The attribute naming the state a new entity starts in. */
    private static final String INITIAL_ATTR = "initial";

    /** The attribute enabling transition history. */
    private static final String HISTORY_ATTR = "history";

    /** The attribute naming the event a transition reacts to. */
    private static final String ON_ATTR = "on";

    /** The attribute holding the repeated transitions. */
    private static final String VALUE_ATTR = "value";

    private SourceStateMachineResolver() {

        // Not instantiable
    }

    /**
     * Returns the name of the state field a {@code @StateMachine} on
     * {@code type} declares, without resolving the rest of the machine.
     *
     * <p>
     * The state changes only through the machine's transitions, so every
     * surface that builds a request — DTO membership, form fields, generated
     * request bodies — reads it to keep the field out of client input.
     * </p>
     *
     * {@snippet :
     *
     * Optional<String> stateField = SourceStateMachineResolver.stateFieldOf(type); // Optional["status"]
     * }
     *
     * @param  type the source type.
     * @return      the state field, or empty when {@code type} declares no
     *              state machine.
     */
    public static Optional<String> stateFieldOf(final SourceType type) {

        return type.annotation(STATE_MACHINE_FQN).flatMap(machine -> machine.stringValue(FIELD_ATTR));
    }

    /**
     * Resolves the {@link StateMachineDescriptor} for the given source type,
     * or {@link StateMachineDescriptor#NONE} when it carries no
     * {@code @StateMachine}.
     *
     * @param  type        the annotated source type.
     * @param  environment the environment used to report invalid declarations
     *                     (missing state field, type-level transition without
     *                     an event) as compile errors.
     * @return             the resolved descriptor, or {@code NONE}.
     */
    public static StateMachineDescriptor resolve(final SourceType type, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> machine = type.annotation(STATE_MACHINE_FQN);

        if (machine.isEmpty()) {

            return StateMachineDescriptor.NONE;
        }
        final String field = machine.get().stringValue(FIELD_ATTR).orElse("");
        final TypeName stateEnum = resolveStateEnum(type, field, environment);

        if (stateEnum == null) {

            return StateMachineDescriptor.NONE;
        }
        final List<TransitionDescriptor> transitions = new ArrayList<>();
        collectMethodTransitions(type, transitions, environment);
        collectTypeTransitions(type, transitions, environment);

        final String initial = resolveInitial(type, machine.get().stringValue(INITIAL_ATTR).orElse(""), stateEnum,
            transitions, environment);
        return new StateMachineDescriptor(field, stateEnum,
            machine.get().booleanValue(HISTORY_ATTR).orElse(Boolean.FALSE), transitions, initial);
    }

    // A create sets this state rather than taking one from the client, so it must be known at compile
    // time: declared, or the single state the graph can only be entered from outside.
    private static String resolveInitial(
        final SourceType type, final String declared, final TypeName stateEnum,
        final List<TransitionDescriptor> transitions, final SourceEnvironment environment) {

        if (!declared.isEmpty()) {

            return checkedConstant(type, declared, stateEnum, environment);
        }
        final Set<String> candidates = StateMachineDescriptor.entryStates(transitions);

        // No resolvable transition means an earlier diagnostic already explains the graph, or there is no
        // graph to start: a second error about the initial state would only repeat it.
        if (candidates.size() == 1 || transitions.isEmpty()) {

            return String.join("", candidates);
        }
        environment.error(PREFIX
            + type.simpleName()
            + "' cannot tell which state a new entity starts in: "
            + describe(candidates)
            + ". Declare it with @StateMachine(initial = \"<STATE>\").", type);
        return "";
    }

    private static String checkedConstant(
        final SourceType type, final String declared, final TypeName stateEnum, final SourceEnvironment environment) {

        final List<String> constants = environment.findType(stateEnum.withoutAnnotations().toString())
            .map(SourceType::enumConstantNames)
            .orElse(List.of(declared));

        if (!constants.contains(declared)) {

            environment.error(PREFIX
                + type.simpleName()
                + "' declares initial state '"
                + declared
                + "', which is not a constant of "
                + stateEnum
                + ". Name one of "
                + constants
                + '.', type);
        }
        return declared;
    }

    private static String describe(final Set<String> candidates) {

        if (candidates.isEmpty()) {

            return "every state is the target of some transition";
        }
        return "several states are never entered by a transition " + candidates;
    }

    private static @Nullable
        TypeName resolveStateEnum(final SourceType type, final String field, final SourceEnvironment environment) {

        for (final SourceProperty property: type.properties()) {

            if (property.simpleName().equals(field)) {

                return property.type().typeName();
            }
        }
        environment.error(PREFIX
            + type.simpleName()
            + "' names state field '"
            + field
            + "' which is not a record component of the entity.", type);
        return null;
    }

    private static void collectMethodTransitions(
        final SourceType type, final List<TransitionDescriptor> transitions, final SourceEnvironment environment) {

        for (final SourceMethod method: type.methods()) {

            method.annotation(TRANSITION_FQN).ifPresent(transition -> {

                final TransitionDescriptor descriptor = readTransition(transition, method.simpleName());

                if (descriptor.internal()) {

                    environment.error(
                        PREFIX
                            + type.simpleName()
                            + "' declares @Transition(internal = true) on method '"
                            + method.simpleName()
                            + "'. 'internal' is supported on type-level transitions only: a method-backed transition "
                            + "is served by the action surface. Move the transition to the type, or drop 'internal'.",
                        type);
                }
                transitions.add(descriptor);
            });
        }
    }

    private static void collectTypeTransitions(
        final SourceType type, final List<TransitionDescriptor> transitions, final SourceEnvironment environment) {

        for (final SourceAnnotation declared: typeTransitions(type)) {

            final TransitionDescriptor descriptor = readTransition(declared, null);

            if (descriptor.event().isEmpty()) {

                environment.error(PREFIX
                    + type.simpleName()
                    + "' declares a type-level @Transition with no 'on' event. A pure state change must name "
                    + "its event explicitly.", type);
                continue;
            }
            transitions.add(descriptor);
        }
    }

    private static List<SourceAnnotation> typeTransitions(final SourceType type) {

        final List<SourceAnnotation> result = new ArrayList<>();
        type.annotation(TRANSITION_FQN).ifPresent(result::add);
        type.annotation(TRANSITIONS_FQN)
            .ifPresent(container -> result.addAll(container.annotationArrayValue(VALUE_ATTR)));
        return result;
    }

    private static
        TransitionDescriptor readTransition(final SourceAnnotation annotation, final @Nullable String method) {

        final String declaredEvent = annotation.stringValue(ON_ATTR).orElse("");
        final String event;

        if (declaredEvent.isEmpty() && method != null) {

            event = method;
        } else {

            event = declaredEvent;
        }
        return new TransitionDescriptor(annotation.stringValue("from").orElse(""), event,
            annotation.stringValue("to").orElse(""), annotation.stringValue("guard").orElse(""), method,
            annotation.stringValue("handler").orElse(""), annotation.booleanValue("internal").orElse(false),
            annotation.enumValue("by").orElse(TransitionDescriptor.EITHER));
    }
}
