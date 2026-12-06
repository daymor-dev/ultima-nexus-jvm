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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the steps declared by {@code @SagaStep} off a {@code @Saga} class.
 *
 * <p>
 * Resolution is vendor-neutral: it reads the declaration through the
 * language-neutral source model, so a saga written in either input language
 * yields the same descriptors and the same diagnostics.
 * </p>
 *
 * {@snippet :
 *
 * List<SagaStepDescriptor> steps = SagaStepReader.read(sagaType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStepDescriptor
 * @since  0.9.0
 */
public final class SagaStepReader {

    /** Fully-qualified name of the saga annotation. */
    public static final String SAGA_FQN = "dev.daymor.ultimanexus.jvm.annotation.Saga";

    /** Fully-qualified name of the saga-step annotation. */
    public static final String SAGA_STEP_FQN = "dev.daymor.ultimanexus.jvm.annotation.SagaStep";

    /** Prefix shared by this reader's diagnostics. */
    private static final String PREFIX = "@Saga on '";

    /** The default step kind. */
    private static final String COMPENSATABLE = "COMPENSATABLE";

    /** The annotation member naming the compensating method. */
    private static final String COMPENSATE = "compensate";

    /** The annotation member naming the step kind. */
    private static final String KIND = "kind";

    /** The annotation member naming the step. */
    private static final String NAME = "name";

    /** The annotation member stating the execution order. */
    private static final String ORDER = "order";

    /** The void return-type name a step with no result reports. */
    private static final String VOID_TYPE = "void";

    private SagaStepReader() {

        // Not instantiable
    }

    /**
     * Reads the saga's steps in execution order.
     *
     * @param  sagaType    the annotated saga class.
     * @param  environment the host compiler services diagnostics are
     *                     reported through.
     * @return             the declared steps in execution order, empty when
     *                     the class carries no usable saga declaration.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    public static List<SagaStepDescriptor> read(final SourceType sagaType, final SourceEnvironment environment) {

        final List<SagaStepDescriptor> steps = collectSteps(sagaType);

        if (steps.isEmpty()) {

            environment.error(
                PREFIX
                    + sagaType.simpleName()
                    + "' declares no step, so the saga would do nothing. Annotate at least one method with @SagaStep.",
                sagaType);
            return List.of();
        }
        final List<SagaStepDescriptor> ordered = new ArrayList<>(steps);
        ordered.sort(Comparator.comparingInt(SagaStepDescriptor::order));

        if (!SagaStepValidator.isValid(sagaType, ordered, environment)) {

            return List.of();
        }
        return ordered;
    }

    private static List<SagaStepDescriptor> collectSteps(final SourceType sagaType) {

        final List<SagaStepDescriptor> steps = new ArrayList<>();
        int declarationIndex = 0;

        for (final SourceMethod method: sagaType.methods()) {

            final Optional<SourceAnnotation> step = method.annotation(SAGA_STEP_FQN);

            if (step.isPresent()) {

                steps.add(readStep(sagaType, method, step.get(), declarationIndex));
                declarationIndex++;
            }
        }
        return steps;
    }

    private static SagaStepDescriptor readStep(
        final SourceType sagaType, final SourceMethod method, final SourceAnnotation annotation,
        final int declarationIndex) {

        final String methodName = method.simpleName();
        final String compensateName = annotation.stringValue(COMPENSATE).orElse("");

        return new SagaStepDescriptor(resolveStepName(annotation.stringValue(NAME).orElse(""), methodName), methodName,
            compensateName, resolveKind(annotation), resolveOrder(annotation, declarationIndex),
            new SagaStepDescriptor.MethodShape(parameters(method),
                !VOID_TYPE.equals(method.returnType().qualifiedName())),
            compensationShape(sagaType, compensateName));
    }

    private static List<SagaStepDescriptor.MethodShape.Parameter> parameters(final SourceMethod method) {

        final List<SagaStepDescriptor.MethodShape.Parameter> resolved = new ArrayList<>();

        for (final SourceProperty parameter: method.parameters()) {

            resolved.add(new SagaStepDescriptor.MethodShape.Parameter(contextKeyFor(parameter.simpleName()),
                parameter.type().qualifiedName()));
        }
        return resolved;
    }

    /**
     * Returns the context key a parameter's value is read under.
     *
     * <p>
     * A step names its parameter after the step that produced the value,
     * so the key is that step's log name. Naming them the same way in
     * both places is what lets the framework wire one step's result into
     * the next step's argument without the author restating it.
     * </p>
     *
     * @param  parameterName the declared parameter name.
     * @return               the context key.
     */
    private static String contextKeyFor(final String parameterName) {

        return kebabCase(parameterName);
    }

    private static
        SagaStepDescriptor.MethodShape compensationShape(final SourceType sagaType, final String compensateName) {

        if (compensateName.isEmpty()) {

            return SagaStepDescriptor.MethodShape.none();
        }

        for (final SourceMethod method: sagaType.methods()) {

            if (compensateName.equals(method.simpleName())) {

                return new SagaStepDescriptor.MethodShape(parameters(method), false);
            }
        }
        return SagaStepDescriptor.MethodShape.none();
    }

    private static String resolveStepName(final String declaredName, final String methodName) {

        if (!declaredName.isEmpty()) {

            return declaredName;
        }
        return kebabCase(methodName);
    }

    private static String resolveKind(final SourceAnnotation annotation) {

        return annotation.enumValue(KIND).filter(declared -> !declared.isEmpty()).orElse(COMPENSATABLE);
    }

    private static int resolveOrder(final SourceAnnotation annotation, final int declarationIndex) {

        return annotation.intValue(ORDER).filter(number -> number != Integer.MAX_VALUE).orElse(declarationIndex);
    }

    /**
     * Converts a camel-case method name to its kebab-case log name.
     *
     * @param  value the method name.
     * @return       the kebab-case name.
     */
    static String kebabCase(final String value) {

        final StringBuilder result = new StringBuilder(value.length() + 4);

        for (int index = 0; index < value.length(); index++) {

            final char character = value.charAt(index);

            if (Character.isUpperCase(character)) {

                if (index > 0) {

                    result.append('-');
                }
                result.append(Character.toLowerCase(character));
            } else {

                result.append(character);
            }
        }
        return result.toString().toLowerCase(Locale.ROOT);
    }
}
