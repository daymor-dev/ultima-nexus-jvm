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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * The resolved lifecycle state machine of a {@code @StateMachine} entity:
 * its state field, state enum type, history flag, and transition graph.
 *
 * <p>
 * Resolution is vendor-neutral — it reads only {@code javax.lang.model}
 * and the framework's {@code @StateMachine} / {@code @Transition}
 * annotations — so the same descriptor drives every transport generator
 * (REST, messaging, reactive) exactly as {@code ActionCatalog} does for
 * business actions. The {@link #NONE} sentinel represents an entity with
 * no state machine; generators gate on {@link #isPresent()}.
 * </p>
 *
 * {@snippet :
 *
 * StateMachineDescriptor machine = SourceStateMachineResolver.resolve(sourceType, processingEnv);
 *
 * if (machine.isPresent()) {
 *
 *     for (TransitionDescriptor transition: machine.transitions()) {
 *
 *         // emit the guarded transition across each transport
 *     }
 * }
 * }
 *
 * @param  stateField    the entity field holding the current state.
 * @param  stateEnumType the state enum type, or {@code null} for
 *                       {@link #NONE}.
 * @param  history       whether to persist a transition-history audit row.
 * @param  transitions   the transition graph in declaration order.
 * @param  initialState  the state a new entity starts in, or empty for
 *                       {@link #NONE}.
 * @author               Malcolm Rozé
 * @see                  TransitionDescriptor
 * @see                  SourceStateMachineResolver
 * @since                0.9.0
 */
public record StateMachineDescriptor(
    String stateField, @Nullable TypeName stateEnumType, boolean history, List<TransitionDescriptor> transitions,
    String initialState) {

    /** Sentinel for an entity with no state machine. */
    public static final StateMachineDescriptor NONE = new StateMachineDescriptor("", null, false, List.of(), "");

    /** The number of entry states that makes the initial state unambiguous. */
    private static final int SINGLE_ENTRY_STATE = 1;

    /**
     * Creates a descriptor with a defensive copy of {@code transitions}.
     *
     * @param stateField    the state field name.
     * @param stateEnumType the state enum type, or {@code null}.
     * @param history       whether transition history is persisted.
     * @param transitions   the transition graph.
     * @param initialState  the state a new entity starts in.
     */
    public StateMachineDescriptor {

        transitions = List.copyOf(transitions);
    }

    /**
     * Creates a descriptor whose initial state is derived from the graph —
     * the single state some transition leaves and none enters, or empty
     * when the graph has no such single state.
     *
     * @param stateField    the state field name.
     * @param stateEnumType the state enum type, or {@code null}.
     * @param history       whether transition history is persisted.
     * @param transitions   the transition graph.
     */
    public StateMachineDescriptor(
        final String stateField, final @Nullable TypeName stateEnumType, final boolean history,
        final List<TransitionDescriptor> transitions) {

        this(stateField, stateEnumType, history, transitions, singleOrEmpty(entryStates(transitions)));
    }

    /**
     * Returns the transitions that belong to the public surface: every transition not declared
     * {@code internal}.
     *
     * @return the public transitions, in declaration order.
     */
    public List<TransitionDescriptor> publicTransitions() {

        return transitions.stream().filter(transition -> !transition.internal()).toList();
    }

    /**
     * Returns the states some transition leaves but none enters, in
     * declaration order — the candidates for the state a new entity starts
     * in.
     *
     * {@snippet :
     *
     * Set<String> candidates = StateMachineDescriptor.entryStates(transitions); // [DRAFT]
     * }
     *
     * @param  transitions the transition graph.
     * @return             the entry-state candidates.
     */
    public static Set<String> entryStates(final List<TransitionDescriptor> transitions) {

        final Set<String> candidates = new LinkedHashSet<>();
        transitions.forEach(transition -> candidates.add(transition.from()));
        transitions.forEach(transition -> candidates.remove(transition.to()));
        return candidates;
    }

    /**
     * Returns whether the given field is this machine's state field, which
     * no request may write.
     *
     * @param  fieldName the field name.
     * @return           {@code true} for the state field of a present machine.
     */
    public boolean isStateField(final String fieldName) {

        return isPresent() && stateField.equals(fieldName);
    }

    /**
     * Returns the type of the state field, or {@link TypeName#OBJECT} for an
     * entity that declares no state machine.
     *
     * {@snippet :
     *
     * TypeName state = metadata.stateMachine().stateType(); // OrderStatus
     * }
     *
     * @return the state enum type; {@code Object} when absent.
     */
    public TypeName stateType() {

        if (stateEnumType == null) {

            return TypeName.OBJECT;
        }
        return stateEnumType;
    }

    /**
     * Returns the name of the accessor that reads the state field off the
     * generated entity.
     *
     * {@snippet :
     *
     * String getter = metadata.stateMachine().stateGetterName(); // "getStatus"
     * }
     *
     * @return the state accessor name.
     */
    public String stateGetterName() {

        return GetterNames.toGetterName(stateField, stateType());
    }

    private static String singleOrEmpty(final Set<String> candidates) {

        if (candidates.size() == SINGLE_ENTRY_STATE) {

            return candidates.iterator().next();
        }
        return "";
    }

    /**
     * Returns whether the entity declares a state machine.
     *
     * @return {@code true} when a state machine is present.
     */
    public boolean isPresent() {

        return stateEnumType != null;
    }

    /**
     * Returns the distinct event names across the graph, in declaration
     * order — the set of transitions to generate one endpoint each for.
     *
     * @return the distinct event names, iteration-order preserved.
     */
    public Set<String> events() {

        final Set<String> events = new LinkedHashSet<>();

        for (final TransitionDescriptor transition: transitions) {

            events.add(transition.event());
        }
        return events;
    }

    /**
     * Returns the transitions driven by the given event, in declaration
     * order. One event may be legal from several source states.
     *
     * @param  event the event name.
     * @return       the transitions for the event, possibly empty.
     */
    public List<TransitionDescriptor> transitionsFor(final String event) {

        final List<TransitionDescriptor> matches = new ArrayList<>();

        for (final TransitionDescriptor transition: transitions) {

            if (transition.event().equals(event)) {

                matches.add(transition);
            }
        }
        return matches;
    }
}
