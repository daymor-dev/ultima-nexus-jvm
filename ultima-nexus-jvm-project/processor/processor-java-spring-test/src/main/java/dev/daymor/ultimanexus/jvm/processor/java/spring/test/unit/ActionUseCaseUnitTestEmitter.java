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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestEntityMetadataResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits {@code {Entity}ActionUseCaseTest} — a {@code MockitoExtension}
 * unit test that exercises each generated action use-case's
 * {@code invoke} in isolation, with its output port and action mapper
 * mocked.
 *
 * <p>
 * Each {@code @Test} drives one action and asserts the orchestration
 * contract for its shape: a self-mutation loads the target, drives the
 * source method, and saves the result; a query returns the source
 * method's value without saving; a void action saves nothing; a static
 * factory persists the freshly-built model; a static query delegates to
 * the source's static method with no collaborators at all. The user's
 * business method is mocked away — the test guards the generated wiring,
 * the layer most likely to regress (it is where the missing
 * {@code @Transactional} once lived), while the source method's own logic
 * stays the user's to test.
 * </p>
 *
 * <p>
 * An action whose parameter type the generator cannot sample, and a bulk
 * mutation (whose use case is driven through the filtered-set default,
 * not a hand-emitted {@code invoke}), are skipped — covered by the
 * functional tier instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class ActionUseCaseUnitTestEmitter {

    /** The class-name suffix. */
    static final String TEST_SUFFIX = "ActionUseCaseTest";

    /** Local-variable name of the use-case under test. */
    private static final String USE_CASE_VAR = "useCase";

    /** Local-variable name of the sample command. */
    private static final String COMMAND_VAR = "command";

    /** Local-variable name of the self-returning entity-builder mock. */
    private static final String BUILDER_VAR = "builder";

    /** Field name of the mocked write output port. */
    private static final String PORT_FIELD = "outputPort";

    /** Field name of the mocked action mapper. */
    private static final String MAPPER_FIELD = "actionMapper";

    /** Field name of the mocked loaded entity. */
    private static final String ENTITY_FIELD = "entity";

    /** Field name of the mocked source projection. */
    private static final String SOURCE_FIELD = "source";

    /** Field name of the mocked transition-table bean (guarded transitions). */
    private static final String TRANSITIONS_FIELD = "transitions";

    /** Field name of the mocked event publisher (transition events). */
    private static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

    /** Field name of the mocked transition-history port. */
    private static final String HISTORY_PORT_FIELD = "transitionHistoryPort";

    /** Codegen template declaring a {@code final} local from a varargs constructor call. */
    private static final String NEW_LOCAL = "final $T $L = new $T($L)";

    /** Codegen template stubbing {@code mapper.toSource(entity) -> source}. */
    private static final String STUB_TO_SOURCE = "$T.given($N.toSource($N)).willReturn($N)";

    /** Codegen template stubbing {@code port.save(entity) -> entity}. */
    private static final String STUB_SAVE = "$T.given($N.save($N)).willReturn($N)";

    /** Codegen template stubbing the compare-and-set write of a transition, which succeeds with the entity. */
    private static final String STUB_CONDITIONAL_WRITE
        = "$T.given($N.updateByIdIf($T.any(), $T.any(), $T.eq($N))).willReturn($T.of($N))";

    /** Codegen template stubbing the compare-and-set write of a transition with an answer. */
    private static final String STUB_CONDITIONAL_WRITE_ANSWER
        = "$T.given($N.updateByIdIf($T.any(), $T.any(), $T.eq($N))).willAnswer($L)";

    /** Codegen template verifying the compare-and-set write of a transition ran. */
    private static final String VERIFY_CONDITIONAL_WRITE
        = "$T.then($N).should().updateByIdIf($T.any(), $T.any(), $T.eq($N))";

    /** Codegen template invoking the use-case with the sample command. */
    private static final String INVOKE = "$N.invoke($N)";

    /** Codegen template verifying {@code port.save(entity)} ran. */
    private static final String VERIFY_SAVE = "$T.then($N).should().save($N)";

    /** Codegen template verifying no save ran. */
    private static final String VERIFY_NO_SAVE = "$T.then($N).should($T.never()).save($T.any())";

    private ActionUseCaseUnitTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the action use-case unit test, or {@code null} when no action
     * is unit-testable.
     *
     * <p>
     * A blocking entity gets a test that mocks the blocking output ports and
     * reads the use case's result directly; a reactive entity gets the
     * {@code StepVerifier} peer emitted by {@link ReactiveActionUseCaseUnitTestEmitter}.
     * </p>
     *
     * @param  element       the entity source element, used to resolve the
     *                       {@code NONE}-vs-other DTO mode that selects the
     *                       write-port and boundary-model names
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    public static @Nullable JavaFile emit(
        final SourceType element, final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (metadata.adapterPlan().isReactive()) {

            return ReactiveActionUseCaseUnitTestEmitter.emit(metadata,
                TestEntityMetadataResolver.isNoneDtoMode(element), processorName, profile);
        }
        final List<ActionDescriptor> actions = testableActions(metadata);

        if (actions.isEmpty()) {

            return null;
        }
        final ActionTestNaming naming
            = new ActionTestNaming(metadata, TestEntityMetadataResolver.isNoneDtoMode(element));
        final String className = metadata.entitySimpleName() + TEST_SUFFIX;

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Unit test for {@link $T}'s generated action use-cases.\n", metadata.entityTypeName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_EXTEND_WITH)
                .addMember(EmitterSupport.VALUE_ATTR, "$T.class", SpringTestClassNames.MOCKITO_EXTENSION)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));

        addMockFields(typeBuilder, naming, anyOperatesOnTarget(actions), anyLoadsEntity(actions));
        addTransitionMockFields(typeBuilder, naming, actions);
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.UNIT, profile);

        for (final ActionDescriptor action: actions) {

            typeBuilder.addMethod(testMethod(action, naming));
        }
        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addMockFields(
        final TypeSpec.Builder typeBuilder, final ActionTestNaming naming, final boolean needsSource,
        final boolean needsEntity) {

        typeBuilder.addField(mockField(naming.writeOutputPortType(), PORT_FIELD));
        typeBuilder.addField(mockField(naming.actionMapperType(), MAPPER_FIELD));

        if (needsEntity) {

            typeBuilder.addField(mockField(naming.domainType(), ENTITY_FIELD));
        }

        if (needsSource) {

            typeBuilder.addField(mockField(naming.sourceType(), SOURCE_FIELD));
        }
    }

    private static void addTransitionMockFields(
        final TypeSpec.Builder typeBuilder, final ActionTestNaming naming, final List<ActionDescriptor> actions) {

        final boolean anyTransition = actions.stream().anyMatch(action -> naming.transitionFor(action) != null);

        if (!anyTransition) {

            return;
        }
        typeBuilder.addField(mockField(naming.transitionsType(), TRANSITIONS_FIELD));

        if (naming.eventsEnabled()) {

            typeBuilder.addField(mockField(SpringTestClassNames.EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD));
        }

        if (naming.historyEnabled()) {

            typeBuilder.addField(mockField(SpringTestClassNames.TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD));
        }
    }

    private static FieldSpec mockField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.MOCKITO_MOCK).build();
    }

    private static MethodSpec testMethod(final ActionDescriptor action, final ActionTestNaming naming) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(testMethodName(action))
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S", displayName(action))
                .build());

        body(method, action, naming);
        return method.build();
    }

    private static
        void body(final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        method.addStatement(NEW_LOCAL, naming.commandType(action), COMMAND_VAR, naming.commandType(action),
            commandArguments(action));

        switch (action.shape()) {

            case SELF_MUTATION -> selfMutationBody(method, action, naming);
            case QUERY -> queryBody(method, action, naming);
            case VOID -> voidBody(method, action, naming);
            case STATIC_FACTORY -> staticFactoryBody(method, action, naming);
            case STATIC_QUERY -> staticQueryBody(method, action, naming);
            default -> {

                // BULK_MUTATION is excluded by testableActions; this arm is unreachable.
            }
        }
    }

    private static void selfMutationBody(
        final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        newUseCase(method, naming, action);
        stubLoadInTransitionScope(method, naming, action);
        stubToSource(method);
        stubTransitionGuard(method, naming.transitionFor(action));
        stubToModel(method);
        stubBuilderMerge(method, naming.domainClassName());

        if (naming.transitionFor(action) != null && naming.persistsConditionally()) {

            stubConditionalWrite(method, naming, action);
            method.addStatement(INVOKE, USE_CASE_VAR, COMMAND_VAR);
            method.addStatement(VERIFY_CONDITIONAL_WRITE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
                SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO,
                ENTITY_FIELD);
            return;
        }
        method.addStatement(STUB_SAVE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD, ENTITY_FIELD, ENTITY_FIELD);
        method.addStatement(INVOKE, USE_CASE_VAR, COMMAND_VAR);
        method.addStatement(VERIFY_SAVE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD, ENTITY_FIELD);
    }

    private static void stubConditionalWrite(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        if (BlockingTransitionScope.appliesTo(naming, action)) {

            method.addStatement(STUB_CONDITIONAL_WRITE_ANSWER, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
                SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO,
                ENTITY_FIELD, BlockingTransitionScope.answer(naming.transitionFor(action)));
            return;
        }
        method.addStatement(STUB_CONDITIONAL_WRITE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO,
            ENTITY_FIELD, SpringTestClassNames.OPTIONAL, ENTITY_FIELD);
    }

    // The use case of a transition on an entity with a second subject runs inside TransitionScopes.call(party, ...),
    // which is what makes the store's own scope the transition's. The store is a mock here, so the load and the write
    // assert the party in force from inside the call: a use case that ran outside it sees the caller's own scope.
    private static void stubLoadInTransitionScope(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        if (!BlockingTransitionScope.appliesTo(naming, action)) {

            stubLoad(method);
            return;
        }
        method.addStatement("$T.given($N.findById($T.any())).willAnswer($L)", SpringTestClassNames.BDD_MOCKITO,
            PORT_FIELD, SpringTestClassNames.BDD_MOCKITO, BlockingTransitionScope.answer(naming.transitionFor(action)));
    }

    /**
     * Stubs the lifecycle-guard preconditions for a transition-backed action,
     * so the woven guard admits the transition: the transition table permits
     * the event from the (mocked) current state, and — for a guarded
     * transition — the guard predicate on the bridged source holds. A no-op
     * when the action backs no transition.
     *
     * @param method     the test-method builder.
     * @param transition the transition the action backs, or {@code null}.
     */
    private static
        void stubTransitionGuard(final MethodSpec.Builder method, final @Nullable TransitionDescriptor transition) {

        if (transition == null) {

            return;
        }
        method.addStatement("$T.given($N.permits($T.any(), $T.eq($S))).willReturn(true)",
            SpringTestClassNames.BDD_MOCKITO, TRANSITIONS_FIELD, SpringTestClassNames.BDD_MOCKITO,
            SpringTestClassNames.BDD_MOCKITO, transition.event());

        if (transition.isGuarded()) {

            method.addStatement("$T.given($N.$L()).willReturn(true)", SpringTestClassNames.BDD_MOCKITO, SOURCE_FIELD,
                transition.guard());
        }
    }

    private static void stubBuilderMerge(final MethodSpec.Builder method, final ClassName entityType) {

        final ClassName builderType = entityType.nestedClass("Builder");
        method.addStatement("final $T $L = $T.mock($T.class, $T.RETURNS_SELF)", builderType, BUILDER_VAR,
            SpringTestClassNames.MOCKITO, builderType, SpringTestClassNames.MOCKITO_ANSWERS);
        method.addStatement("$T.given($N.toBuilder()).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD,
            BUILDER_VAR);
        method.addStatement("$T.given($L.build()).willReturn($N)", SpringTestClassNames.BDD_MOCKITO, BUILDER_VAR,
            ENTITY_FIELD);
    }

    private static void stubToModel(final MethodSpec.Builder method) {

        method.addStatement("$T.given($N.toModel($T.any())).willReturn($N)", SpringTestClassNames.BDD_MOCKITO,
            MAPPER_FIELD, SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD);
    }

    private static
        void queryBody(final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        newUseCase(method, naming, action);
        stubLoad(method);
        stubToSource(method);
        method.addStatement(INVOKE, USE_CASE_VAR, COMMAND_VAR);
        verifyNoSave(method);
    }

    private static
        void voidBody(final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        newUseCase(method, naming, action);
        stubLoad(method);
        stubToSource(method);
        method.addStatement(INVOKE, USE_CASE_VAR, COMMAND_VAR);
        verifyNoSave(method);
    }

    private static void staticFactoryBody(
        final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        newUseCase(method, naming, action);
        stubToModel(method);
        method.addStatement(STUB_SAVE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD, ENTITY_FIELD, ENTITY_FIELD);
        method.addStatement(INVOKE, USE_CASE_VAR, COMMAND_VAR);
        method.addStatement(VERIFY_SAVE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD, ENTITY_FIELD);
    }

    private static void stubToSource(final MethodSpec.Builder method) {

        method.addStatement(STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD, ENTITY_FIELD, SOURCE_FIELD);
    }

    private static void verifyNoSave(final MethodSpec.Builder method) {

        method.addStatement(VERIFY_NO_SAVE, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO);
    }

    private static void staticQueryBody(
        final MethodSpec.Builder method, final ActionDescriptor action, final ActionTestNaming naming) {

        method.addStatement("final $T $L = new $T()", naming.useCaseType(action), USE_CASE_VAR,
            naming.useCaseType(action));
        method.addStatement("$T.assertThat($N.invoke($N)).isEqualTo($T.$L($L))",
            SpringTestClassNames.ASSERTJ_ASSERTIONS, USE_CASE_VAR, COMMAND_VAR, naming.sourceType(),
            action.methodName(), staticCallArguments(action));
    }

    private static
        void newUseCase(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        final ClassName useCaseType = naming.useCaseType(action);

        if (naming.transitionFor(action) == null) {

            method.addStatement("final $T $L = new $T($N, $N)", useCaseType, USE_CASE_VAR, useCaseType, PORT_FIELD,
                MAPPER_FIELD);
            return;
        }
        final StringJoiner arguments = new StringJoiner(", ");
        arguments.add(PORT_FIELD);
        arguments.add(MAPPER_FIELD);
        arguments.add(TRANSITIONS_FIELD);

        if (naming.eventsEnabled()) {

            arguments.add(EVENT_PUBLISHER_FIELD);
        }

        if (naming.historyEnabled()) {

            arguments.add(HISTORY_PORT_FIELD);
        }
        method.addStatement(NEW_LOCAL, useCaseType, USE_CASE_VAR, useCaseType, arguments.toString());
    }

    private static void stubLoad(final MethodSpec.Builder method) {

        method.addStatement("$T.given($N.findById($T.any())).willReturn($T.of($N))", SpringTestClassNames.BDD_MOCKITO,
            PORT_FIELD, SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.OPTIONAL, ENTITY_FIELD);
    }

    private static CodeBlock commandArguments(final ActionDescriptor action) {

        final List<CodeBlock> arguments = new ArrayList<>();

        if (action.operatesOnTarget()) {

            arguments.add(CodeBlock.of("$T.randomUUID()", UUID.class));
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(ActionSampleLiteral.of(parameter.type(), parameter.name()));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private static CodeBlock staticCallArguments(final ActionDescriptor action) {

        final List<CodeBlock> arguments = new ArrayList<>();

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(ActionSampleLiteral.of(parameter.type(), parameter.name()));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private static String testMethodName(final ActionDescriptor action) {

        return "should" + NamingConventions.capitalize(action.methodName()) + "HonorItsUseCaseContract";
    }

    private static String displayName(final ActionDescriptor action) {

        return action.methodName() + " use-case honors its " + shapeLabel(action.shape()) + " contract";
    }

    static String shapeLabel(final ActionShape shape) {

        return switch (shape) {

            case SELF_MUTATION -> "self-mutation";
            case QUERY -> "query";
            case VOID -> "void";
            case STATIC_FACTORY -> "static-factory";
            case STATIC_QUERY -> "static-query";
            case BULK_MUTATION -> "bulk-mutation";
        };
    }

    private static boolean anyLoadsEntity(final List<ActionDescriptor> actions) {

        return actions.stream().anyMatch(action -> action.shape() != ActionShape.STATIC_QUERY);
    }

    private static boolean anyOperatesOnTarget(final List<ActionDescriptor> actions) {

        for (final ActionDescriptor action: actions) {

            if (action.operatesOnTarget()) {

                return true;
            }
        }
        return false;
    }

    private static List<ActionDescriptor> testableActions(final EntityMetadata metadata) {

        final List<ActionDescriptor> testable = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (isTestable(action)) {

                testable.add(action);
            }
        }
        return testable;
    }

    private static boolean isTestable(final ActionDescriptor action) {

        if (action.isBulk()) {

            return false;
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            if (ActionSampleLiteral.of(parameter.type(), parameter.name()) == null) {

                return false;
            }
        }
        return true;
    }
}
