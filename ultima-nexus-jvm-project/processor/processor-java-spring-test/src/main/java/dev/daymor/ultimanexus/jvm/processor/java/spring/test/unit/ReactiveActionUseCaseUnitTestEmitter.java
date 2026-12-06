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
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits {@code {Entity}ActionUseCaseTest} for an entity served by the reactive stack — the {@code StepVerifier} peer of
 * the blocking {@link ActionUseCaseUnitTestEmitter} output.
 *
 * <p>
 * A reactive use case answers a {@code Flow.Publisher} composed over reactive output ports, so the generated test
 * mocks those ports and the action mapper, lets the real use case build its pipeline, and drives the publisher with
 * Reactor's {@code StepVerifier} (bounded by a timeout, never an open-ended wait). Each instance action gets two tests:
 * the orchestration contract of its shape (a self-mutation loads the row, runs the user's method and writes the result
 * back, a query emits the method's value and writes nothing, a void action completes empty and writes nothing) and the
 * missing-target contract (an absent row fails the publisher with {@code NotFoundException} and writes nothing). A
 * static factory persists the freshly built model; a static query emits the static method's value with no collaborator
 * at all. A write runs through a real {@code ReactiveWriteTransaction} that has no transaction manager, which runs the
 * write unchanged. On an {@code @OwnedBy} entity an instance action runs inside the caller's ownership scope, so the
 * test mocks the scope resolver and the registry the use case reads its policy from.
 * </p>
 *
 * <p>
 * An action backed by a lifecycle transition is a self-mutation whose use case also carries the transition table, the
 * write transaction and the post-save effects (event, handler, history). Its test mocks those collaborators too and
 * pins the whole contract: a legal event runs the method, moves the row through the compare-and-set write (never a
 * plain save or update) and runs each effect; an event the table does not permit, a guard that rejects the row and a
 * compare-and-set that matches nothing (a concurrent transition won) each fail the publisher with
 * {@code TransitionRejectedException} and write nothing.
 * </p>
 *
 * <p>
 * A transition-backed action on an {@code @OwnedBy} entity runs its load and its compare-and-set write inside the scope
 * the transition narrows the caller's to (the owner, the second subject or either, as {@code @Transition(by = ...)}
 * declares). The test resolves a caller's scope, narrows it exactly as the use case must and stubs the load and the
 * write for that scope alone, so a use case that dropped or widened the scope reaches no stub and fails. A further test
 * has the store answer nothing for that scope: the row of another subject is refused as not found, nothing is written
 * and no effect runs.
 * </p>
 *
 * <p>
 * Not covered here, and left to the functional tier: a bulk action (driven through the filtered-write series, not a
 * hand-emitted pipeline), an action whose parameters or, for a query, whose result the
 * generator cannot sample, and an action on an entity whose identifier is not a UUID, long, integer or string.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ActionUseCaseUnitTestEmitter
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class ReactiveActionUseCaseUnitTestEmitter {

    /** Field name of the mocked reactive write output port. */
    static final String PORT_FIELD = "outputPort";

    /** Field name of the mocked action mapper. */
    static final String MAPPER_FIELD = "actionMapper";

    /** Field name of the mocked loaded entity. */
    static final String ENTITY_FIELD = "entity";

    /** Field name of the mocked source projection. */
    static final String SOURCE_FIELD = "source";

    /** Field name of the bound every wait is held to. */
    static final String TIMEOUT_FIELD = "TIMEOUT";

    /** Local-variable name of the use-case under test. */
    static final String USE_CASE_VAR = "useCase";

    /** Local-variable name of the sample command. */
    static final String COMMAND_VAR = "command";

    /** Local-variable name of the target identifier. */
    static final String ID_VAR = "id";

    /** Codegen template stubbing {@code mapper.toSource(entity) -> source}. */
    static final String STUB_TO_SOURCE = "$T.given($N.toSource($N)).willReturn($N)";

    /** Codegen template stubbing {@code mapper.toModel(any) -> entity}. */
    static final String STUB_TO_MODEL = "$T.given($N.toModel($T.any())).willReturn($N)";

    /** Codegen template answering a publisher that emits nothing. */
    static final String EMITS_NOTHING = "$T.toFlow($T.empty())";

    /** Codegen template starting a {@code StepVerifier} over the use case's publisher. */
    static final String VERIFY_START = "$T.create($T.toFlux($N.invoke($N)))";

    /** Codegen template ending a {@code StepVerifier} that expects completion. */
    static final String VERIFY_COMPLETE = ".expectComplete().verify($N)";

    /** Codegen template verifying the load ran. */
    static final String VERIFY_LOADED = "$T.then($N).should().findById($L)";

    /** Codegen template verifying the store saw nothing beyond what was already verified. */
    static final String NO_MORE_INTERACTIONS = "$T.then($N).shouldHaveNoMoreInteractions()";

    /** Codegen template expecting one emitted value. */
    static final String EXPECT_NEXT = ".expectNext($N)";

    /** Prefix of every generated test-method name. */
    static final String SHOULD = "should";

    /** Local-variable name of the scope the caller resolves to. */
    static final String CALLER_SCOPE_VAR = "callerScope";

    /** Local-variable name of the scope a transition narrows the caller's to. */
    static final String TRANSITION_SCOPE_VAR = "transitionScope";

    /** Codegen template stubbing the load of the target row. */
    static final String STUB_FIND_BY_ID = "$T.given($N.findById($L)).willReturn($L)";

    /** Field name of the mocked ownership scope resolver. */
    private static final String RESOLVER_FIELD = "scopeResolver";

    /** Field name of the mocked ownership registry. */
    private static final String REGISTRY_FIELD = "ownershipRegistry";

    /** Field name of the mocked ownership policy. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** Local-variable name of the self-returning entity-builder mock. */
    private static final String BUILDER_VAR = "builder";

    /** Local-variable name of the value a query is expected to emit. */
    private static final String EXPECTED_VAR = "expected";

    /** Prefix of the local variable holding one sampled parameter. */
    private static final String ARGUMENT_PREFIX = "argument";

    /** Codegen template declaring a {@code final} local from a constructor call. */
    private static final String NEW_LOCAL = "final $T $L = new $T($L)";

    /** Codegen template answering a publisher that emits the entity. */
    private static final String EMITS_ENTITY = "$T.toFlow($T.just($N))";

    /** Codegen template declaring a {@code final} local from a literal. */
    private static final String LOCAL = "final $T $L = $L";

    /** The owner the sampled caller's scope is bound to. */
    private static final String OWNER_SAMPLE = "owner";

    /** Name of the unit test's {@code Mockito} {@code any()} matcher. */
    private static final String ANY = "any";

    private ReactiveActionUseCaseUnitTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the reactive action use-case unit test, or {@code null} when no action is unit-testable.
     *
     * @param  metadata      the entity metadata
     * @param  noneMode      whether the entity is in {@code NONE} DTO mode, which selects the write-port and
     *                       boundary-model names
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    static @Nullable JavaFile emit(
        final EntityMetadata metadata, final boolean noneMode, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        final ActionTestNaming naming = new ActionTestNaming(metadata, noneMode);
        final List<ActionDescriptor> actions = testableActions(metadata);

        if (actions.isEmpty()) {

            return null;
        }
        final TypeSpec.Builder typeBuilder = TypeSpec
            .classBuilder(metadata.entitySimpleName() + ActionUseCaseUnitTestEmitter.TEST_SUFFIX)
            .addJavadoc("Unit test for {@link $T}'s generated reactive action use-cases.\n", metadata.entityTypeName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_EXTEND_WITH)
                .addMember(EmitterSupport.VALUE_ATTR, "$T.class", SpringTestClassNames.MOCKITO_EXTENSION)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.UNIT, profile);
        typeBuilder.addField(FieldSpec
            .builder(SpringTestClassNames.DURATION, TIMEOUT_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addJavadoc("The bound every wait on a publisher is held to.\n")
            .initializer("$T.ofSeconds(5)", SpringTestClassNames.DURATION)
            .build());
        addMockFields(typeBuilder, naming, actions);

        for (final ActionDescriptor action: actions) {

            typeBuilder.addMethod(contractTest(metadata, naming, action));

            if (action.operatesOnTarget()) {

                typeBuilder.addMethod(missingTargetTest(metadata, naming, action));
            }
            final TransitionDescriptor transition = naming.transitionFor(action);

            if (transition != null) {

                typeBuilder
                    .addMethod(ReactiveTransitionActionCases.illegalEventTest(metadata, naming, action, transition));
                typeBuilder
                    .addMethod(ReactiveTransitionActionCases.concurrentLossTest(metadata, naming, action, transition));

                if (transition.isGuarded()) {

                    typeBuilder.addMethod(
                        ReactiveTransitionActionCases.guardRejectedTest(metadata, naming, action, transition));
                }

                if (ownedInstance(naming, action)) {

                    typeBuilder.addMethod(ReactiveTransitionActionCases.outsideScopeTest(metadata, naming, action));
                }
            }
        }
        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addMockFields(
        final TypeSpec.Builder typeBuilder, final ActionTestNaming naming, final List<ActionDescriptor> actions) {

        typeBuilder.addField(mockField(naming.writeOutputPortType(), PORT_FIELD));
        typeBuilder.addField(mockField(naming.actionMapperType(), MAPPER_FIELD));
        typeBuilder.addField(mockField(naming.domainType(), ENTITY_FIELD));

        if (actions.stream().anyMatch(ActionDescriptor::operatesOnTarget)) {

            typeBuilder.addField(mockField(naming.sourceType(), SOURCE_FIELD));
        }

        ReactiveTransitionActionCases.addMockFields(typeBuilder, naming, actions);

        if (actions.stream().anyMatch(action -> ownedInstance(naming, action))) {

            typeBuilder.addField(mockField(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, RESOLVER_FIELD));
            typeBuilder.addField(mockField(ReactiveLinkClassNames.OWNERSHIP_REGISTRY, REGISTRY_FIELD));
            typeBuilder.addField(mockField(ReactiveLinkClassNames.OWNERSHIP_POLICY, POLICY_FIELD));
        }
    }

    static FieldSpec mockField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.MOCKITO_MOCK).build();
    }

    private static MethodSpec contractTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action) {

        final MethodSpec.Builder method
            = testMethod(SHOULD + NamingConventions.capitalize(action.methodName()) + "HonorItsUseCaseContract",
                action.methodName()
                    + " use-case honors its "
                    + ActionUseCaseUnitTestEmitter.shapeLabel(action.shape())
                    + " contract");
        declareCommand(method, metadata, naming, action);

        switch (action.shape()) {

            case SELF_MUTATION -> ReactiveTransitionActionCases.selfMutationOrTransition(method, naming, action);
            case QUERY -> query(method, naming, action);
            case VOID -> voidAction(method, naming, action);
            case STATIC_FACTORY -> staticFactory(method, naming, action);
            case STATIC_QUERY -> staticQuery(method, naming, action);
            default -> {

                // BULK_MUTATION is excluded by testableActions; this arm is unreachable.
            }
        }
        return method.build();
    }

    private static MethodSpec missingTargetTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action) {

        final MethodSpec.Builder method = testMethod(
            SHOULD + NamingConventions.capitalize(action.methodName()) + "FailAsNotFoundWhenTargetIsMissing",
            action.methodName() + " use-case fails as not found when its target row is missing");
        declareCommand(method, metadata, naming, action);
        newUseCase(method, naming, action);
        stubScope(method, naming, action);
        method.addStatement(STUB_FIND_BY_ID, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            findByIdArguments(naming, action),
            CodeBlock.of(EMITS_NOTHING, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO));
        method.addStatement(VERIFY_START + ".expectError($T.class).verify($N)", SpringTestClassNames.STEP_VERIFIER,
            ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR, StateMachineClassNames.NOT_FOUND_EXCEPTION,
            TIMEOUT_FIELD);
        method.addStatement(VERIFY_LOADED, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            findByIdArguments(naming, action));
        method.addStatement(NO_MORE_INTERACTIONS, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD);
        return method.build();
    }

    static MethodSpec.Builder testMethod(final String name, final String displayName) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S", displayName)
                .build());
    }

    static void declareCommand(
        final MethodSpec.Builder method, final EntityMetadata metadata, final ActionTestNaming naming,
        final ActionDescriptor action) {

        final List<CodeBlock> arguments = new ArrayList<>();

        if (action.operatesOnTarget()) {

            method.addStatement(LOCAL, metadata.boxedIdType(), ID_VAR, idSample(metadata.boxedIdType()));
            arguments.add(CodeBlock.of("$L", ID_VAR));
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            method.addStatement(LOCAL, parameter.type(), argumentVar(parameter),
                ActionSampleLiteral.of(parameter.type(), parameter.name()));
            arguments.add(CodeBlock.of("$L", argumentVar(parameter)));
        }
        method.addStatement(NEW_LOCAL, naming.commandType(action), COMMAND_VAR, naming.commandType(action),
            CodeBlock.join(arguments, ", "));
    }

    private static String argumentVar(final ActionDescriptor.Parameter parameter) {

        return ARGUMENT_PREFIX + NamingConventions.capitalize(parameter.name());
    }

    static void selfMutation(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        newUseCase(method, naming, action);
        stubScope(method, naming, action);
        stubLoad(method, naming, action);
        method.addStatement(STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD, ENTITY_FIELD, SOURCE_FIELD);
        method.addStatement(STUB_TO_MODEL, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD,
            SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD);
        method.addStatement("$T.given($N.getId()).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD,
            ID_VAR);
        stubBuilderMerge(method, naming.domainClassName());
        method.addStatement("$T.given($N.updateById($L)).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            updateByIdArguments(naming, action), emitsEntity());
        method.addStatement(VERIFY_START + EXPECT_NEXT + VERIFY_COMPLETE, SpringTestClassNames.STEP_VERIFIER,
            ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR, ENTITY_FIELD, TIMEOUT_FIELD);
        verifySourceCalled(method, action);
        method.addStatement("$T.then($N).should().updateById($L)", SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            updateByIdArguments(naming, action));
    }

    private static
        void query(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        newUseCase(method, naming, action);
        stubScope(method, naming, action);
        stubLoad(method, naming, action);
        method.addStatement(STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD, ENTITY_FIELD, SOURCE_FIELD);
        method.addStatement(LOCAL, action.returnType(), EXPECTED_VAR,
            ActionSampleLiteral.of(action.returnType(), action.methodName()));
        method.addStatement("$T.given($N.$L($L)).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, SOURCE_FIELD,
            action.methodName(), sourceArguments(action), EXPECTED_VAR);
        method.addStatement(VERIFY_START + EXPECT_NEXT + VERIFY_COMPLETE, SpringTestClassNames.STEP_VERIFIER,
            ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR, EXPECTED_VAR, TIMEOUT_FIELD);
        verifyReadOnly(method, naming, action);
    }

    private static
        void voidAction(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        newUseCase(method, naming, action);
        stubScope(method, naming, action);
        stubLoad(method, naming, action);
        method.addStatement(STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD, ENTITY_FIELD, SOURCE_FIELD);
        method.addStatement(VERIFY_START + VERIFY_COMPLETE, SpringTestClassNames.STEP_VERIFIER,
            ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR, TIMEOUT_FIELD);
        verifyReadOnly(method, naming, action);
    }

    private static void staticFactory(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        newUseCase(method, naming, action);
        method.addStatement(STUB_TO_MODEL, SpringTestClassNames.BDD_MOCKITO, MAPPER_FIELD,
            SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD);
        method.addStatement("$T.given($N.save($N)).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            ENTITY_FIELD, emitsEntity());
        method.addStatement(VERIFY_START + EXPECT_NEXT + VERIFY_COMPLETE, SpringTestClassNames.STEP_VERIFIER,
            ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR, ENTITY_FIELD, TIMEOUT_FIELD);
        method.addStatement("$T.then($N).should().save($N)", SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            ENTITY_FIELD);
    }

    private static void staticQuery(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        newUseCase(method, naming, action);
        method.addStatement(
            "$T.create($T.toMono($N.invoke($N)).map($T::of).defaultIfEmpty($T.empty()))"
                + ".expectNext($T.ofNullable($T.$L($L)))"
                + VERIFY_COMPLETE,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW, USE_CASE_VAR, COMMAND_VAR,
            SpringTestClassNames.OPTIONAL, SpringTestClassNames.OPTIONAL, SpringTestClassNames.OPTIONAL,
            naming.sourceType(), action.methodName(), sourceArguments(action), TIMEOUT_FIELD);
    }

    static
        void newUseCase(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        final ClassName useCaseType = naming.useCaseType(action);

        if (action.shape() == ActionShape.STATIC_QUERY) {

            method.addStatement("final $T $L = new $T()", useCaseType, USE_CASE_VAR, useCaseType);
            return;
        }

        if (ownedInstance(naming, action)) {

            method.addStatement("$T.given($N.policyFor($S)).willReturn($T.of($N))", SpringTestClassNames.BDD_MOCKITO,
                REGISTRY_FIELD, naming.entitySimpleName(), SpringTestClassNames.OPTIONAL, POLICY_FIELD);
        }
        final List<CodeBlock> arguments = new ArrayList<>();
        arguments.add(CodeBlock.of("$N", PORT_FIELD));
        arguments.add(CodeBlock.of("$N", MAPPER_FIELD));

        final TransitionDescriptor transition = naming.transitionFor(action);

        if (transition != null) {

            ReactiveTransitionActionCases.addConstructorArguments(arguments, naming, transition);
        } else if (action.persistsResult()) {

            arguments.add(CodeBlock.of("new $T(null)", ReactorClassNames.REACTIVE_WRITE_TRANSACTION));
        }

        if (ownedInstance(naming, action)) {

            arguments.add(CodeBlock.of("$N", RESOLVER_FIELD));
            arguments.add(CodeBlock.of("$N", REGISTRY_FIELD));
        }
        method.addStatement(NEW_LOCAL, useCaseType, USE_CASE_VAR, useCaseType, CodeBlock.join(arguments, ", "));
    }

    static
        void stubScope(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        if (!ownedInstance(naming, action)) {

            return;
        }
        final TransitionDescriptor transition = naming.transitionFor(action);

        if (transition == null) {

            method.addStatement("$T.given($N.scopeFor($N)).willReturn($T.just($T.ownedOnly($S)))",
                SpringTestClassNames.BDD_MOCKITO, RESOLVER_FIELD, POLICY_FIELD, ReactorClassNames.MONO,
                ReactiveLinkClassNames.OWNERSHIP_SCOPE, OWNER_SAMPLE);
            return;
        }
        // A transition is loaded and written in the scope its party narrows the caller's to, so the test resolves a
        // caller's scope and narrows it the way the use case must; a use case that used any other scope reaches no
        // stub.
        final CodeBlock caller;

        if (naming.twoParty()) {

            caller = CodeBlock.of("$T.ownedOnly($S).withParty()", ReactiveLinkClassNames.OWNERSHIP_SCOPE, OWNER_SAMPLE);
        } else {

            caller = CodeBlock.of("$T.ownedOnly($S)", ReactiveLinkClassNames.OWNERSHIP_SCOPE, OWNER_SAMPLE);
        }
        method.addStatement(LOCAL, ReactiveLinkClassNames.OWNERSHIP_SCOPE, CALLER_SCOPE_VAR, caller);
        method.addStatement("final $T $L = $L.$L()", ReactiveLinkClassNames.OWNERSHIP_SCOPE, TRANSITION_SCOPE_VAR,
            CALLER_SCOPE_VAR, transition.scopeMethod());
        method.addStatement("$T.given($N.scopeFor($N)).willReturn($T.just($L))", SpringTestClassNames.BDD_MOCKITO,
            RESOLVER_FIELD, POLICY_FIELD, ReactorClassNames.MONO, CALLER_SCOPE_VAR);
    }

    static
        void stubLoad(final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        method.addStatement(STUB_FIND_BY_ID, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            findByIdArguments(naming, action), emitsEntity());
    }

    static CodeBlock emitsEntity() {

        return CodeBlock.of(EMITS_ENTITY, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO, ENTITY_FIELD);
    }

    static CodeBlock findByIdArguments(final ActionTestNaming naming, final ActionDescriptor action) {

        if (ownedInstance(naming, action) && naming.transitionFor(action) != null) {

            return CodeBlock.of("$T.eq($L), $T.eq($L)", SpringTestClassNames.BDD_MOCKITO, TRANSITION_SCOPE_VAR,
                SpringTestClassNames.BDD_MOCKITO, ID_VAR);
        }

        if (ownedInstance(naming, action)) {

            return CodeBlock.of("$T.$L(), $T.eq($L)", SpringTestClassNames.BDD_MOCKITO, ANY,
                SpringTestClassNames.BDD_MOCKITO, ID_VAR);
        }
        return CodeBlock.of("$L", ID_VAR);
    }

    private static CodeBlock updateByIdArguments(final ActionTestNaming naming, final ActionDescriptor action) {

        if (ownedInstance(naming, action)) {

            return CodeBlock.of("$T.$L(), $T.eq($L), $T.eq($N)", SpringTestClassNames.BDD_MOCKITO, ANY,
                SpringTestClassNames.BDD_MOCKITO, ID_VAR, SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD);
        }
        return CodeBlock.of("$L, $N", ID_VAR, ENTITY_FIELD);
    }

    static void stubBuilderMerge(final MethodSpec.Builder method, final ClassName entityType) {

        final ClassName builderType = entityType.nestedClass("Builder");
        method.addStatement("final $T $L = $T.mock($T.class, $T.RETURNS_SELF)", builderType, BUILDER_VAR,
            SpringTestClassNames.MOCKITO, builderType, SpringTestClassNames.MOCKITO_ANSWERS);
        method.addStatement("$T.given($N.toBuilder()).willReturn($L)", SpringTestClassNames.BDD_MOCKITO, ENTITY_FIELD,
            BUILDER_VAR);
        method.addStatement("$T.given($L.build()).willReturn($N)", SpringTestClassNames.BDD_MOCKITO, BUILDER_VAR,
            ENTITY_FIELD);
    }

    static void verifySourceCalled(final MethodSpec.Builder method, final ActionDescriptor action) {

        method.addStatement("$T.then($N).should().$L($L)", SpringTestClassNames.BDD_MOCKITO, SOURCE_FIELD,
            action.methodName(), sourceArguments(action));
    }

    private static void verifyReadOnly(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        verifySourceCalled(method, action);
        method.addStatement(VERIFY_LOADED, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD,
            findByIdArguments(naming, action));
        method.addStatement(NO_MORE_INTERACTIONS, SpringTestClassNames.BDD_MOCKITO, PORT_FIELD);
    }

    private static CodeBlock sourceArguments(final ActionDescriptor action) {

        final List<CodeBlock> arguments = new ArrayList<>();

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(CodeBlock.of("$L", argumentVar(parameter)));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private static @Nullable CodeBlock idSample(final TypeName idType) {

        final CodeBlock sample;

        if (idType.equals(ClassName.get(UUID.class))) {

            sample = CodeBlock.of("$T.randomUUID()", UUID.class);
        } else if (idType.equals(ClassName.get(Long.class))) {

            sample = CodeBlock.of("1L");
        } else if (idType.equals(ClassName.get(Integer.class))) {

            sample = CodeBlock.of("1");
        } else if (idType.equals(ClassName.get(String.class))) {

            sample = CodeBlock.of("$S", "sample-id");
        } else {

            sample = null;
        }
        return sample;
    }

    static boolean ownedInstance(final ActionTestNaming naming, final ActionDescriptor action) {

        return naming.owned() && action.operatesOnTarget();
    }

    private static List<ActionDescriptor> testableActions(final EntityMetadata metadata) {

        final List<ActionDescriptor> testable = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (isTestable(metadata, action)) {

                testable.add(action);
            }
        }
        return testable;
    }

    private static boolean isTestable(final EntityMetadata metadata, final ActionDescriptor action) {

        final boolean idSampleable = !action.operatesOnTarget() || idSample(metadata.boxedIdType()) != null;
        final boolean resultSampleable
            = action.shape() != ActionShape.QUERY || ActionSampleLiteral.of(action.returnType(), "result") != null;
        final boolean parametersSampleable = action.parameters()
            .stream()
            .allMatch(parameter -> ActionSampleLiteral.of(parameter.type(), parameter.name()) != null);

        return !action.isBulk() && idSampleable && resultSampleable && parametersSampleable;
    }
}
