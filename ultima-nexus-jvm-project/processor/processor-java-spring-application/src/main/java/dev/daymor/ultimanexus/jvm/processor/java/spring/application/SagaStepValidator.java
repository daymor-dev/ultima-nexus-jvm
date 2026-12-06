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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reports every structural problem with a saga's declared steps.
 *
 * <p>
 * Enforced at compile time rather than when the saga runs, because a
 * saga that cannot unwind is worth refusing before it has committed
 * anything: discovering mid-transaction that a compensation does not
 * exist means the work is already done in another service and can no
 * longer be undone.
 * </p>
 *
 * {@snippet :
 *
 * boolean sound = SagaStepValidator.isValid(sagaType, steps, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStepReader
 * @since  0.9.0
 */
@SuppressWarnings("PMD.GuardLogStatement")
final class SagaStepValidator {

    /** Prefix shared by this validator's diagnostics. */
    private static final String PREFIX = "@Saga on '";

    /** How a step is referred to in a validation message. */
    private static final String STEP_INFIX = "' step '";

    /** The step kind naming a compensatable step. */
    private static final String COMPENSATABLE = "COMPENSATABLE";

    /** The step kind naming the point of no return. */
    private static final String PIVOT = "PIVOT";

    /** How many pivot steps a coherent saga may declare. */
    private static final int MAX_PIVOTS = 1;

    private SagaStepValidator() {

        // Not instantiable
    }

    /**
     * Reports every structural problem with the declared steps.
     *
     * @param  sagaType    the annotated saga class.
     * @param  steps       the declared steps in execution order.
     * @param  environment where diagnostics are reported.
     * @return             {@code true} when the saga can execute.
     */
    static boolean isValid(
        final SourceType sagaType, final List<SagaStepDescriptor> steps, final SourceEnvironment environment) {

        return hasResolvableCompensations(sagaType, steps, environment)
            && hasUniqueNames(sagaType, steps, environment)
            && hasAtMostOnePivot(sagaType, steps, environment);
    }

    /**
     * Reports a compensatable step whose compensation is missing or
     * unresolvable, and a non-compensatable one that declares a
     * compensation that would never run.
     *
     * @param  sagaType    the annotated saga class.
     * @param  steps       the declared steps.
     * @param  environment where diagnostics are reported.
     * @return             {@code true} when every compensation resolves.
     */
    private static boolean hasResolvableCompensations(
        final SourceType sagaType, final List<SagaStepDescriptor> steps, final SourceEnvironment environment) {

        final Set<String> methods = methodNames(sagaType);
        boolean valid = true;

        for (final SagaStepDescriptor step: steps) {

            if (COMPENSATABLE.equals(step.kind()) && !step.hasCompensation()) {

                environment.error(PREFIX
                    + sagaType.simpleName()
                    + STEP_INFIX
                    + step.stepName()
                    + "' is compensatable but names no compensation, so a later failure could not "
                    + "undo it. Add compensate = \"...\", or declare it as a pivot or retriable step.", sagaType);
                valid = false;
            } else if (!COMPENSATABLE.equals(step.kind()) && step.hasCompensation()) {

                environment.error(PREFIX
                    + sagaType.simpleName()
                    + STEP_INFIX
                    + step.stepName()
                    + "' is "
                    + step.kind()
                    + ", which is never compensated, yet names a compensation that would never run.", sagaType);
                valid = false;
            } else if (step.hasCompensation() && !methods.contains(step.compensateName())) {

                environment.error(PREFIX
                    + sagaType.simpleName()
                    + STEP_INFIX
                    + step.stepName()
                    + "' names compensation '"
                    + step.compensateName()
                    + "', which this class does not declare. Add the method, or correct "
                    + "the name.", sagaType);
                valid = false;
            }
        }
        return valid;
    }

    /**
     * Reports two steps sharing a log name.
     *
     * @param  sagaType    the annotated saga class.
     * @param  steps       the declared steps.
     * @param  environment where diagnostics are reported.
     * @return             {@code true} when every name is unique.
     */
    private static boolean hasUniqueNames(
        final SourceType sagaType, final List<SagaStepDescriptor> steps, final SourceEnvironment environment) {

        final Set<String> seen = new HashSet<>(steps.size());
        boolean valid = true;

        for (final SagaStepDescriptor step: steps) {

            if (!seen.add(step.stepName())) {

                environment.error(PREFIX
                    + sagaType.simpleName()
                    + "' declares two steps named '"
                    + step.stepName()
                    + "'. A resumed saga identifies its steps by name, so they must be unique; set name = \"...\" "
                    + "on one of them.", sagaType);
                valid = false;
            }
        }
        return valid;
    }

    /**
     * Reports more than one pivot step.
     *
     * @param  sagaType    the annotated saga class.
     * @param  steps       the declared steps.
     * @param  environment where diagnostics are reported.
     * @return             {@code true} when at most one pivot is declared.
     */
    private static boolean hasAtMostOnePivot(
        final SourceType sagaType, final List<SagaStepDescriptor> steps, final SourceEnvironment environment) {

        final List<String> pivots
            = steps.stream().filter(step -> PIVOT.equals(step.kind())).map(SagaStepDescriptor::stepName).toList();

        if (pivots.size() > MAX_PIVOTS) {

            environment.error(PREFIX
                + sagaType.simpleName()
                + "' declares "
                + pivots.size()
                + " pivot steps "
                + pivots
                + ". A saga has one point of no return; the steps after it are retriable, not pivots.", sagaType);
            return false;
        }
        return true;
    }

    /**
     * Returns every method name the class declares.
     *
     * @param  sagaType the annotated saga class.
     * @return          the declared method names.
     */
    private static Set<String> methodNames(final SourceType sagaType) {

        final Set<String> names = new HashSet<>();

        for (final SourceMethod method: sagaType.methods()) {

            names.add(method.simpleName());
        }
        return names;
    }
}
