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

package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The immutable {@code (currentState, event) -> nextState} graph of an
 * entity's lifecycle, and the vendor-neutral engine that evaluates it.
 *
 * <p>
 * This is the whole state-machine engine: a deterministic lookup over a
 * fixed graph, carrying no framework or library type. The generated code
 * for a {@code @StateMachine} entity builds one table from its
 * {@code @Transition} declarations, then asks it which state an event
 * leads to ({@link #target}) and which events are legal from a state
 * ({@link #eventsFrom}). Guards are not held here — they are pure entity
 * predicates the generated use case evaluates against the loaded entity
 * before consulting the table — so the table stays a pure structural
 * graph, independent of any entity instance.
 * </p>
 *
 * <p>
 * Iteration order is preserved in declaration order, so the legal events
 * a state exposes — and therefore the {@code GET /{id}/transitions} list
 * and the HATEOAS transition links — are emitted deterministically.
 * </p>
 *
 * {@snippet :
 *
 * TransitionTable<OrderStatus> table = TransitionTable.<OrderStatus>builder()
 *     .add(OrderStatus.DRAFT, "submit", OrderStatus.SUBMITTED)
 *     .add(OrderStatus.SUBMITTED, "ship", OrderStatus.SHIPPED)
 *     .add(OrderStatus.SUBMITTED, "cancel", OrderStatus.CANCELLED)
 *     .build();
 *
 * Optional<OrderStatus> next = table.target(OrderStatus.DRAFT, "submit"); // SUBMITTED
 *
 * Set<String> legal = table.eventsFrom(OrderStatus.SUBMITTED);            // [ship, cancel]
 * }
 *
 * @param  <S> the entity's business state enum type.
 * @author     Malcolm Rozé
 * @see        TransitionResult
 * @since      0.9.0
 */
public final class TransitionTable<S extends Enum<S>> {

    /** The legal events declared from each source state, in declaration order. */
    private final Map<S, Set<String>> eventsByState;

    /** The target state reached by each {@code (state, event)} pair. */
    private final Map<S, Map<String, S>> targetsByState;

    private TransitionTable(final Map<S, Set<String>> events, final Map<S, Map<String, S>> targets) {

        this.eventsByState = events;
        this.targetsByState = targets;
    }

    /**
     * Creates a builder accumulating transitions in declaration order.
     *
     * @param  <S> the state enum type.
     * @return     a new builder.
     */
    public static <S extends Enum<S>> Builder<S> builder() {

        return new Builder<>();
    }

    /**
     * Returns the state an event leads to from the given current state,
     * or empty when no transition is declared for that pair.
     *
     * @param  from  the current state.
     * @param  event the event name.
     * @return       the target state, or empty when the event is not
     *               legal from {@code from}.
     */
    public Optional<S> target(final S from, final String event) {

        final Map<String, S> byEvent = targetsByState.get(from);

        if (byEvent == null) {

            return Optional.empty();
        }
        return Optional.ofNullable(byEvent.get(event));
    }

    /**
     * Returns whether an event is structurally legal from the given
     * state — that is, a transition is declared for the pair. A
     * {@code true} result does not account for a guard predicate, which
     * the caller evaluates separately against the entity instance.
     *
     * @param  from  the current state.
     * @param  event the event name.
     * @return       {@code true} when a transition is declared.
     */
    public boolean permits(final S from, final String event) {

        final Map<String, S> byEvent = targetsByState.get(from);
        return byEvent != null && byEvent.containsKey(event);
    }

    /**
     * Returns the events legal from the given state, in declaration
     * order, as an unmodifiable set. Guards are not applied here.
     *
     * @param  from the current state.
     * @return      the legal event names from {@code from}, possibly
     *              empty, iteration-order preserved.
     */
    public Set<String> eventsFrom(final S from) {

        return eventsByState.getOrDefault(from, Set.of());
    }

    /**
     * Returns the source states that declare at least one transition, in
     * declaration order.
     *
     * @return the source states, iteration-order preserved.
     */
    public List<S> sourceStates() {

        return Collections.unmodifiableList(new ArrayList<>(eventsByState.keySet()));
    }

    /**
     * Accumulates transitions for a {@link TransitionTable} in
     * declaration order.
     *
     * @param  <S> the state enum type.
     * @author     Malcolm Rozé
     * @see        TransitionTable
     * @since      0.9.0
     */
    public static final class Builder<S extends Enum<S>> {

        /** The legal events declared from each source state, in declaration order. */
        private final Map<S, Set<String>> events = new LinkedHashMap<>();

        /** The target state reached by each {@code (state, event)} pair. */
        private final Map<S, Map<String, S>> targets = new LinkedHashMap<>();

        private Builder() {

            // Use TransitionTable.builder()
        }

        /**
         * Declares one transition edge.
         *
         * @param  from  the source state.
         * @param  event the event name.
         * @param  to    the target state.
         * @return       this builder.
         */
        public Builder<S> add(final S from, final String event, final S to) {

            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(event, "event");
            Objects.requireNonNull(to, "to");
            events.computeIfAbsent(from, key -> new LinkedHashSet<>()).add(event);
            targets.computeIfAbsent(from, key -> new LinkedHashMap<>()).put(event, to);
            return this;
        }

        /**
         * Builds the immutable, order-preserving transition table.
         *
         * @return the transition table.
         */
        @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
        public TransitionTable<S> build() {

            final Map<S, Set<String>> frozenEvents = new LinkedHashMap<>(events.size());

            for (final Map.Entry<S, Set<String>> entry: events.entrySet()) {

                frozenEvents.put(entry.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue())));
            }
            final Map<S, Map<String, S>> frozenTargets = new LinkedHashMap<>(targets.size());

            for (final Map.Entry<S, Map<String, S>> entry: targets.entrySet()) {

                frozenTargets.put(entry.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(entry.getValue())));
            }
            return new TransitionTable<>(Collections.unmodifiableMap(frozenEvents),
                Collections.unmodifiableMap(frozenTargets));
        }
    }
}
