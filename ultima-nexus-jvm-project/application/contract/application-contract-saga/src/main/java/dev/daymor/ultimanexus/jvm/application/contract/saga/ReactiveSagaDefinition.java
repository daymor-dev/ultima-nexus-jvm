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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Reactive peer of {@link SagaDefinition} — a named, ordered sequence of
 * asynchronous steps forming one business transaction.
 *
 * <p>
 * Enforces the same structural rules as the blocking definition: step
 * names are unique so a resumed saga is unambiguous about what already
 * ran, and at most one step is the pivot because there cannot be two
 * points of no return.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSagaDefinition definition
 *     = ReactiveSagaDefinition.of("place-order", ReactiveSagaStep.compensatable("reserve-stock", reserve, release),
 *         ReactiveSagaStep.pivot("capture-payment", capture));
 * }
 *
 * @param  name  the saga's stable name, used in the durable log and in
 *               diagnostics.
 * @param  steps the steps, in execution order.
 * @author       Malcolm Rozé
 * @see          SagaDefinition
 * @see          ReactiveSagaCoordinatorPort
 * @since        0.9.0
 */
public record ReactiveSagaDefinition(String name, List<ReactiveSagaStep> steps) {

    /** The name of the steps component, for null checks. */
    private static final String STEPS = "steps";

    /** How a saga is referred to in a validation message. */
    private static final String SAGA_PREFIX = "Saga '";

    /** How many pivot steps a coherent saga may declare. */
    private static final int MAX_PIVOTS = 1;

    /**
     * Creates a definition, rejecting a shape that cannot execute
     * coherently.
     *
     * @param name  the saga's stable name, never {@code null} or blank.
     * @param steps the steps in execution order, never {@code null} or
     *              empty, with unique names and at most one pivot.
     */
    public ReactiveSagaDefinition {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(steps, STEPS);

        if (name.isBlank()) {

            throw new IllegalArgumentException("A saga needs a non-blank name to appear in the log");
        }

        if (steps.isEmpty()) {

            throw new IllegalArgumentException(SAGA_PREFIX + name + "' declares no steps");
        }
        steps = Collections.unmodifiableList(new ArrayList<>(steps));
        rejectDuplicateNames(name, steps);
        rejectMultiplePivots(name, steps);
    }

    /**
     * Creates a definition from steps given in execution order.
     *
     * @param  name  the saga's stable name, never {@code null}.
     * @param  steps the steps in execution order, never {@code null}.
     * @return       the definition, never {@code null}.
     */
    public static ReactiveSagaDefinition of(final String name, final ReactiveSagaStep... steps) {

        Objects.requireNonNull(steps, STEPS);
        return new ReactiveSagaDefinition(name, List.of(steps));
    }

    /**
     * Fails when two steps share a name.
     *
     * @param sagaName the saga's name, for the message.
     * @param steps    the steps to check.
     */
    private static void rejectDuplicateNames(final String sagaName, final List<ReactiveSagaStep> steps) {

        final Set<String> seen = new HashSet<>(steps.size());

        for (final ReactiveSagaStep step: steps) {

            if (!seen.add(step.name())) {

                throw new IllegalArgumentException(SAGA_PREFIX
                    + sagaName
                    + "' declares two steps named '"
                    + step.name()
                    + "'; a resumed saga identifies steps by name, so they must be unique");
            }
        }
    }

    /**
     * Fails when more than one step is the pivot.
     *
     * @param sagaName the saga's name, for the message.
     * @param steps    the steps to check.
     */
    private static void rejectMultiplePivots(final String sagaName, final List<ReactiveSagaStep> steps) {

        final List<String> pivots
            = steps.stream().filter(step -> step.kind() == SagaStepKind.PIVOT).map(ReactiveSagaStep::name).toList();

        if (pivots.size() > MAX_PIVOTS) {

            throw new IllegalArgumentException(SAGA_PREFIX
                + sagaName
                + "' declares "
                + pivots.size()
                + " pivot steps "
                + pivots
                + "; there can be only one point of no return");
        }
    }

    /**
     * Returns the step at the given position.
     *
     * @param  index the zero-based position.
     * @return       the step, never {@code null}.
     */
    public ReactiveSagaStep stepAt(final int index) {

        return steps.get(index);
    }

    /**
     * Returns how many steps the saga has.
     *
     * @return the step count, always positive.
     */
    public int size() {

        return steps.size();
    }
}
