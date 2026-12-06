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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ReactiveTransitionsControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits {@code {Entity}TransitionsControllerIT} for an entity with a lifecycle state machine served by the reactive
 * REST stack: a {@code @WebFluxTest} slice of the generated {@code {Entity}TransitionsController}, which is the
 * controller that serves a transition-backed action (the action controller leaves it out).
 *
 * <p>
 * The controller's collaborators are the find-by-id port, the transition table and one reactive use case per public
 * transition, each supplied as a {@code @MockitoBean}. One {@code @Test} per sampleable transition stubs its use case
 * to answer an empty publisher, posts the request the controller is documented to serve ({@code POST /{id}/{event}}
 * with a JSON body when the transition's method takes parameters), expects the success status family and verifies the
 * use case received exactly the command the request carries. What the transition then does to the row is the
 * business of the use-case unit test and of the functional tier.
 * </p>
 *
 * <p>
 * The controller of an {@code @OwnedBy} entity resolves the caller's scope and reads its ownership policy from the
 * registry when it is built, so the slice supplies the scope resolver as a mock and a real registry holding the
 * entity's generated ownership contribution. One more test proves the read of the legal events runs inside the scope
 * the resolver answers: the row is reachable in that scope alone, so a controller that read it in any other scope
 * (or in none) would answer no events.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile slice = ReactiveTransitionsControllerSliceTestEmitter.emit(metadata, "proc.Name", profile);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveActionControllerSliceTestEmitter
 * @since  0.9.0
 */
final class ReactiveTransitionsControllerSliceTestEmitter {

    /** Suffix of the generated slice test class. */
    private static final String IT_SUFFIX = "TransitionsControllerIT";

    /** Field name of the autowired {@code WebTestClient}. */
    private static final String CLIENT_FIELD = "webTestClient";

    /** Field name of the mocked find-by-id port. */
    private static final String FIND_BY_ID_FIELD = "findByIdPort";

    /** Field name of the mocked transition table. */
    private static final String TRANSITIONS_FIELD = "transitions";

    /** Local-variable name of the expected command. */
    private static final String COMMAND_VAR = "expected";

    /** Codegen template of a class literal. */
    private static final String CLASS_VALUE = "$T.class";

    /** Field name of the mocked scope resolver of an owned entity. */
    private static final String SCOPE_RESOLVER_FIELD = "scopeResolver";

    /** Name of the nested configuration supplying the ownership registry. */
    private static final String OWNERSHIP_BEANS = "OwnershipBeans";

    /** Suffix of the field holding the mocked use case of a transition. */
    private static final String USE_CASE_SUFFIX = "UseCase";

    private ReactiveTransitionsControllerSliceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the transitions controller slice test, or {@code null} when the entity has no state machine or
     * has no transition the generator can sample.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    static @Nullable JavaFile emit(
        final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (!metadata.hasStateMachine()) {

            return null;
        }
        final List<TransitionDescriptor> served = metadata.stateMachine().publicTransitions();
        final List<TransitionDescriptor> testable = served.stream().filter(it -> isTestable(metadata, it)).toList();

        if (testable.isEmpty()) {

            return null;
        }
        final ClassName controller
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "TransitionsController");
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + IT_SUFFIX)
            .addJavadoc("Reactive controller-slice integration test for {@link $T}'s lifecycle transitions.\n",
                controller)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.WEB_FLUX_TEST)
                .addMember("controllers", CLASS_VALUE, controller)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.INTEGRATION, profile);
        typeBuilder.addField(FieldSpec.builder(SpringTestClassNames.WEB_TEST_CLIENT, CLIENT_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.AUTOWIRED)
            .build());
        typeBuilder.addField(FieldSpec
            .builder(ParameterizedTypeName.get(findByIdPort(metadata), metadata.boxedIdType(),
                DomainTypes.domainOf(metadata)), FIND_BY_ID_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
            .build());
        typeBuilder.addField(
            FieldSpec.builder(new StateMachineNaming(metadata).transitionsType(), TRANSITIONS_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
                .build());

        for (final TransitionDescriptor transition: served) {

            typeBuilder.addField(FieldSpec
                .builder(ReactiveTransitionsControllerGenerator.useCaseType(metadata, transition),
                    useCaseField(transition), Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
                .build());
        }

        for (final TransitionDescriptor transition: testable) {

            typeBuilder.addMethod(testMethod(metadata, transition));
        }

        if (metadata.owned()) {

            addOwnershipBeans(typeBuilder, metadata);

            if (ActionSampleLiteral.idPath(metadata.boxedIdType()) != null) {

                typeBuilder.addMethod(scopedReadTest(metadata));
            }
        }
        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static ClassName findByIdPort(final EntityMetadata metadata) {

        if (metadata.owned()) {

            return StateMachineClassNames.REACTIVE_INPUT_PORT_FIND_BY_ID_OWNED;
        }
        return StateMachineClassNames.REACTIVE_INPUT_PORT_FIND_BY_ID;
    }

    // The controller of an owned entity is built from a scope resolver and the registry its policy is read from.
    private static void addOwnershipBeans(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        final ClassName contribution
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "EntityOwnershipContribution");
        typeBuilder.addField(
            FieldSpec.builder(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, SCOPE_RESOLVER_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
                .build());
        typeBuilder.addType(TypeSpec.classBuilder(OWNERSHIP_BEANS)
            .addModifiers(Modifier.STATIC)
            .addJavadoc("The registry the controller reads its ownership policy from when it is built.\n")
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.TEST_CONFIGURATION)
                .addMember("proxyBeanMethods", "false")
                .build())
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
                .addMember(EmitterSupport.VALUE_ATTR, CLASS_VALUE, contribution)
                .build())
            .addMethod(MethodSpec.methodBuilder("ownershipRegistry")
                .addAnnotation(SpringClassNames.BEAN)
                .returns(ReactiveLinkClassNames.OWNERSHIP_REGISTRY)
                .addParameter(ParameterSpec.builder(contribution, "contribution").addModifiers(Modifier.FINAL).build())
                .addStatement("return $T.of($T.of(contribution))", ReactiveLinkClassNames.OWNERSHIP_REGISTRY,
                    ClassName.get(List.class))
                .build())
            .build());
    }

    private static MethodSpec scopedReadTest(final EntityMetadata metadata) {

        final String id = "id";
        final ClassName domain = DomainTypes.domainOf(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("shouldAnswerTheLegalEventsOfARowInTheCallersScope")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S",
                    "transitions endpoint advertises the events of a row in the caller's scope")
                .build());
        method.addStatement("final $T $L = $L", metadata.boxedIdType(), id,
            ActionSampleLiteral.idValue(metadata.boxedIdType()));
        method.addStatement("final $T scope = $T.ownedOnly($S)", ReactiveLinkClassNames.OWNERSHIP_SCOPE,
            ReactiveLinkClassNames.OWNERSHIP_SCOPE, "owner");
        method.addStatement("final $T row = $T.mock($T.class)", domain, SpringTestClassNames.MOCKITO, domain);
        method.addStatement("$T.given($N.scopeFor($T.any())).willReturn($T.just(scope))",
            SpringTestClassNames.BDD_MOCKITO, SCOPE_RESOLVER_FIELD, SpringTestClassNames.BDD_MOCKITO,
            ReactorClassNames.MONO);
        // The row is reachable in this scope alone: any other scope reaches the unstubbed port and finds nothing.
        method.addStatement("$T.given($N.findById($T.eq(scope), $T.eq($L))).willReturn($T.toFlow($T.just(row)))",
            SpringTestClassNames.BDD_MOCKITO, FIND_BY_ID_FIELD, SpringTestClassNames.BDD_MOCKITO,
            SpringTestClassNames.BDD_MOCKITO, id, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO);
        method.addStatement("$T.given($N.legalEvents($T.any())).willReturn($T.of($S))",
            SpringTestClassNames.BDD_MOCKITO, TRANSITIONS_FIELD, SpringTestClassNames.BDD_MOCKITO,
            StateMachineClassNames.SET, firstEvent(metadata));
        method.addStatement("$N.get().uri($S).exchange().expectStatus().isOk().expectBody().json($S)", CLIENT_FIELD,
            metadata.restPath() + "/" + ActionSampleLiteral.idPath(metadata.boxedIdType()) + "/transitions",
            "[\"" + firstEvent(metadata) + "\"]");
        return method.build();
    }

    private static String firstEvent(final EntityMetadata metadata) {

        return metadata.stateMachine().publicTransitions().get(0).event();
    }

    private static boolean isTestable(final EntityMetadata metadata, final TransitionDescriptor transition) {

        if (ActionSampleLiteral.idPath(metadata.boxedIdType()) == null) {

            return false;
        }
        return !transition.hasMethod()
            || ActionControllerSliceTestEmitter
                .isSampleable(ReactiveTransitionsControllerGenerator.actionFor(metadata, transition));
    }

    private static String useCaseField(final TransitionDescriptor transition) {

        return NamingConventions.decapitalize(transition.event()) + USE_CASE_SUFFIX;
    }

    private static MethodSpec testMethod(final EntityMetadata metadata, final TransitionDescriptor transition) {

        final String useCase = useCaseField(transition);
        final ClassName commandType = ReactiveTransitionsControllerGenerator.commandType(metadata, transition);
        final List<ActionDescriptor.Parameter> parameters = parametersOf(metadata, transition);
        final MethodSpec.Builder method = MethodSpec
            .methodBuilder("should" + NamingConventions.capitalize(transition.event()) + "BindAndInvokeItsUseCase")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S",
                    transition.event() + " endpoint binds its request and invokes its use case")
                .build());
        method.addStatement("final $T $L = new $T($L)", commandType, COMMAND_VAR, commandType,
            commandArguments(metadata, parameters));
        method.addStatement("$T.given($N.invoke($T.any())).willReturn($T.toFlow($T.empty()))",
            SpringTestClassNames.BDD_MOCKITO, useCase, SpringTestClassNames.BDD_MOCKITO, ReactorClassNames.REACTOR_FLOW,
            ReactorClassNames.MONO);
        method.addStatement("$N.post().uri($S)$L.exchange().expectStatus().is2xxSuccessful()", CLIENT_FIELD,
            metadata.restPath()
                + "/"
                + ActionSampleLiteral.idPath(metadata.boxedIdType())
                + "/"
                + NamingConventions.toKebabCase(transition.event()),
            body(metadata, transition));
        method.addStatement("$T.then($N).should().invoke($L)", SpringTestClassNames.BDD_MOCKITO, useCase, COMMAND_VAR);
        return method.build();
    }

    private static List<ActionDescriptor.Parameter> parametersOf(
        final EntityMetadata metadata, final TransitionDescriptor transition) {

        if (!transition.hasMethod()) {

            return List.of();
        }
        return ReactiveTransitionsControllerGenerator.actionFor(metadata, transition).parameters();
    }

    private static
        CodeBlock commandArguments(final EntityMetadata metadata, final List<ActionDescriptor.Parameter> parameters) {

        final List<CodeBlock> arguments = new ArrayList<>();
        arguments.add(ActionSampleLiteral.idValue(metadata.boxedIdType()));

        for (final ActionDescriptor.Parameter parameter: parameters) {

            arguments.add(ActionSampleLiteral.javaValue(parameter.type(), parameter.name()));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private static CodeBlock body(final EntityMetadata metadata, final TransitionDescriptor transition) {

        if (parametersOf(metadata, transition).isEmpty()) {

            return CodeBlock.of("");
        }
        final String json = ActionSliceRequestEmitter
            .requestBody(ReactiveTransitionsControllerGenerator.actionFor(metadata, transition));

        return CodeBlock.of(".contentType($T.APPLICATION_JSON).bodyValue($S)", SpringTestClassNames.MEDIA_TYPE, json);
    }
}
