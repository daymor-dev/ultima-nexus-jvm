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
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Generates the saga definition and runner for a {@code @Saga} class.
 *
 * <p>
 * Emits one {@code @Configuration} class holding a {@code SagaDefinition}
 * bean assembled from the declared steps, plus a runner that hands the
 * definition to the application's coordinator. The user's methods stay
 * exactly as written — the generated code adapts them to the neutral
 * step contract rather than replacing them, so a step remains an ordinary
 * method that can be called and tested directly.
 * </p>
 *
 * <p>
 * Steps are emitted in the order the reader resolved, and each
 * compensatable step is paired with its named method at generation time.
 * Because the pairing is fixed in the emitted definition, a compensation
 * can never be missing at the moment it is needed.
 * </p>
 *
 * <p>
 * The emitted class is deliberately <em>not</em> {@code final}. Spring
 * subclasses a {@code @Configuration} class to intercept its bean
 * methods, and refuses to start against one it cannot extend.
 * </p>
 *
 * {@snippet :
 *
 * SagaDefinitionGenerator generator = new SagaDefinitionGenerator("com.example", "PlaceOrder", "place-order", steps);
 *
 * JavaFile file = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStepDescriptor
 * @since  0.9.0
 */
public final class SagaDefinitionGenerator {

    /** The package Spring's configuration annotations live in. */
    private static final String CONTEXT_ANNOTATION_PACKAGE = "org.springframework.context.annotation";

    /** The package the neutral saga contracts live in. */
    private static final String SAGA_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.saga";

    /** The {@code @Configuration} annotation. */
    private static final ClassName CONFIGURATION = ClassName.get(CONTEXT_ANNOTATION_PACKAGE, "Configuration");

    /** The {@code @Bean} annotation. */
    private static final ClassName BEAN = ClassName.get(CONTEXT_ANNOTATION_PACKAGE, "Bean");

    /** The neutral saga-definition type. */
    private static final ClassName SAGA_DEFINITION = ClassName.get(SAGA_CONTRACT_PACKAGE, "SagaDefinition");

    /** The neutral saga-step type. */
    private static final ClassName SAGA_STEP = ClassName.get(SAGA_CONTRACT_PACKAGE, "SagaStep");

    /** The suffix of the generated configuration class. */
    private static final String CONFIG_SUFFIX = "SagaConfig";

    /** The parameter name of the user's saga class. */
    private static final String SAGA_PARAMETER = "saga";

    /** The parameter name of a step's context. */
    private static final String CONTEXT_PARAMETER = "context";

    /** The package the generated class is emitted into. */
    private final String packageName;

    /** The simple name of the user's saga class. */
    private final String sagaClassName;

    /** The saga's stable name in the durable log. */
    private final String sagaName;

    /** The declared steps, in execution order. */
    private final List<SagaStepDescriptor> steps;

    /**
     * Creates a generator for one saga.
     *
     * @param packageName   the package to emit into.
     * @param sagaClassName the user's saga class's simple name.
     * @param sagaName      the saga's stable log name.
     * @param steps         the declared steps, in execution order.
     */
    public SagaDefinitionGenerator(
        final String packageName, final String sagaClassName, final String sagaName,
        final List<SagaStepDescriptor> steps) {

        this.packageName = packageName;
        this.sagaClassName = sagaClassName;
        this.sagaName = sagaName;
        this.steps = List.copyOf(steps);
    }

    /**
     * Generates the saga's configuration class.
     *
     * @return the generated file.
     */
    public JavaFile generate() {

        final TypeSpec type = TypeSpec.classBuilder(sagaClassName + CONFIG_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(CONFIGURATION)
            .addJavadoc("Wires the $L saga's step definition.\n\n@since 0.9.0\n", sagaName)
            .addMethod(definitionMethod())
            .build();

        return JavaFile.builder(packageName, type).skipJavaLangImports(true).indent("    ").build();
    }

    /**
     * Builds the bean method assembling the saga definition.
     *
     * @return the method.
     */
    private MethodSpec definitionMethod() {

        return MethodSpec.methodBuilder(beanMethodName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(BEAN)
            .returns(SAGA_DEFINITION)
            .addParameter(ParameterSpec.builder(ClassName.get(packageName, sagaClassName), SAGA_PARAMETER)
                .addModifiers(Modifier.FINAL)
                .build())
            .addJavadoc(
                "Assembles the $L saga from its declared steps.\n\n"
                    + "@param $L the saga's business methods.\n@return the saga definition.\n",
                sagaName, SAGA_PARAMETER)
            .addCode(definitionBody())
            .build();
    }

    /**
     * Returns the bean method's name, derived from the saga class.
     *
     * @return the method name.
     */
    private String beanMethodName() {

        return Character.toLowerCase(sagaClassName.charAt(0)) + sagaClassName.substring(1) + "Definition";
    }

    /**
     * Builds the body assembling every step in order.
     *
     * @return the code block.
     */
    private CodeBlock definitionBody() {

        final CodeBlock.Builder body = CodeBlock.builder().add("return $T.of($S", SAGA_DEFINITION, sagaName);

        for (final SagaStepDescriptor step: steps) {

            body.add(",\n    $L", stepExpression(step));
        }
        return body.add(");\n").build();
    }

    /**
     * Builds one step's construction expression.
     *
     * @param  step the step to emit.
     * @return      the code block.
     */
    private CodeBlock stepExpression(final SagaStepDescriptor step) {

        if (step.hasCompensation()) {

            return CodeBlock.of("$T.compensatable($S, $L, $L)", SAGA_STEP, step.stepName(),
                actionLambda(step, step.methodName(), step.action()),
                actionLambda(step, step.compensateName(), step.compensation()));
        }
        return CodeBlock.of("$T.$L($S, $L)", SAGA_STEP, factoryFor(step.kind()), step.stepName(),
            actionLambda(step, step.methodName(), step.action()));
    }

    /**
     * Returns the neutral factory method matching a declared kind.
     *
     * @param  kind the step kind's constant name.
     * @return      the factory method's name.
     */
    private static String factoryFor(final String kind) {

        return kind.toLowerCase(Locale.ROOT);
    }

    /**
     * Builds the lambda adapting one of the user's methods to the
     * neutral step contract.
     *
     * <p>
     * Each parameter is read from the saga context by its own name, so a
     * step declares what it needs in its signature and the framework
     * supplies it from what earlier steps published. A step that returns
     * a value publishes it under the step's own name, which is how a
     * compensation later finds the reservation or receipt its action
     * produced.
     * </p>
     *
     * @param  step       the step being emitted.
     * @param  methodName the user's method to call.
     * @param  shape      the method's parameters and result.
     * @return            the code block.
     */
    private CodeBlock actionLambda(
        final SagaStepDescriptor step, final String methodName, final SagaStepDescriptor.MethodShape shape) {

        final boolean publishesResult = shape.returnsValue();
        final CodeBlock.Builder call = CodeBlock.builder().add("$L -> { ", CONTEXT_PARAMETER);

        if (publishesResult) {

            call.add("return $L.with($S, $L.$L(", CONTEXT_PARAMETER, step.stepName(), SAGA_PARAMETER, methodName);
        } else {

            call.add("$L.$L(", SAGA_PARAMETER, methodName);
        }
        appendArguments(call, shape.parameters());

        if (publishesResult) {

            return call.add(")); }").build();
        }
        return call.add("); return $L; }", CONTEXT_PARAMETER).build();
    }

    /**
     * Appends the context reads supplying a method's arguments.
     *
     * @param call       the call being built.
     * @param parameters the method's parameters.
     */
    private static void appendArguments(
        final CodeBlock.Builder call, final List<SagaStepDescriptor.MethodShape.Parameter> parameters) {

        for (int index = 0; index < parameters.size(); index++) {

            if (index > 0) {

                call.add(", ");
            }
            final SagaStepDescriptor.MethodShape.Parameter parameter = parameters.get(index);
            call.add("$L.require($S, $L.class)", CONTEXT_PARAMETER, parameter.contextKey(), parameter.type());
        }
    }
}
