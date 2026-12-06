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

import java.util.List;
import java.util.Objects;

/**
 * One saga step read off an annotated method, in vendor-neutral form.
 *
 * <p>
 * The value {@link SagaStepReader} produces and
 * {@code SagaCoordinatorGenerator} emits from, so nothing between the two
 * depends on the annotation model or on the coordinator's runtime types.
 * </p>
 *
 * @param  stepName       the step's stable name in the durable log.
 * @param  methodName     the annotated method performing the step.
 * @param  compensateName the method undoing it, empty for a pivot or
 *                        retriable step.
 * @param  kind           the step's kind, as the annotation names it.
 * @param  order          the declared position, lowest first.
 * @param  action         the action method's shape.
 * @param  compensation   the compensating method's shape, empty for a
 *                        pivot or retriable step.
 * @author                Malcolm Rozé
 * @see                   SagaStepReader
 * @since                 0.9.0
 */
public record SagaStepDescriptor(
    String stepName, String methodName, String compensateName, String kind, int order, MethodShape action,
    MethodShape compensation) {

    /**
     * Creates a step descriptor.
     *
     * @param stepName       the step's log name, never {@code null}.
     * @param methodName     the action method's name, never {@code null}.
     * @param compensateName the compensating method's name, never
     *                       {@code null}; empty when the step has none.
     * @param kind           the step kind's enum constant name, never
     *                       {@code null}.
     * @param order          the declared position.
     * @param action         the action method's shape, never
     *                       {@code null}.
     * @param compensation   the compensation's shape, never
     *                       {@code null}.
     */
    public SagaStepDescriptor {

        Objects.requireNonNull(stepName, "stepName");
        Objects.requireNonNull(methodName, "methodName");
        Objects.requireNonNull(compensateName, "compensateName");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(compensation, "compensation");
    }

    /**
     * Returns whether the step declares a compensation.
     *
     * @return {@code true} when a compensating method is named.
     */
    public boolean hasCompensation() {

        return !compensateName.isEmpty();
    }

    /**
     * What the generator needs to know about one of the user's methods
     * to call it: which values to read from the context, and whether its
     * result is published back into it.
     *
     * @param  parameters   the parameters, read from the saga context
     *                      in order.
     * @param  returnsValue whether the method returns a value to
     *                      publish.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record MethodShape(List<Parameter> parameters, boolean returnsValue) {

        /**
         * Creates a method shape.
         *
         * @param parameters   the parameters, never {@code null}.
         * @param returnsValue whether the result is published.
         */
        public MethodShape {

            Objects.requireNonNull(parameters, "parameters");
            parameters = List.copyOf(parameters);
        }

        /**
         * Returns the shape of a method taking nothing and returning
         * nothing.
         *
         * @return the empty shape.
         */
        public static MethodShape none() {

            return new MethodShape(List.of(), false);
        }

        /**
         * One parameter of a saga method: the context key its value is
         * read under, and the type it is read as.
         *
         * <p>
         * The key is the step name of whichever step published the
         * value, which is why a step's parameter is named after the
         * step it depends on rather than after the value itself.
         * </p>
         *
         * @param  contextKey the key the value was published under.
         * @param  type       the parameter's declared type.
         * @author            Malcolm Rozé
         * @since             0.9.0
         */
        public record Parameter(String contextKey, String type) {

            /**
             * Creates a parameter.
             *
             * @param contextKey the context key, never {@code null}.
             * @param type       the declared type, never {@code null}.
             */
            public Parameter {

                Objects.requireNonNull(contextKey, "contextKey");
                Objects.requireNonNull(type, "type");
            }
        }
    }
}
