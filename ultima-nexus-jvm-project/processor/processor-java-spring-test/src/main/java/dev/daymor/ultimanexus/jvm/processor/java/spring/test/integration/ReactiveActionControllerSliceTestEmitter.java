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
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ReactiveActionControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits {@code {Entity}ActionControllerIT} for an entity served by the reactive REST stack — a {@code @WebFluxTest}
 * slice of the generated {@code {Entity}ActionController}, the reactive peer of the {@code @WebMvcTest} slice of the
 * blocking stack.
 *
 * <p>
 * The controller's only collaborators are the reactive use cases of the actions it serves, so each is supplied as a
 * {@code @MockitoBean}. One {@code @Test} per sampleable non-bulk action stubs its use case to answer an empty
 * publisher, sends the request the controller is documented to serve (verb, path, JSON body) through
 * {@code WebTestClient}, expects the success status family and verifies the use case received exactly the command the
 * request carries: the path variable, the validated body and the command construction are all asserted, not just a
 * route that exists. A bulk action (query-string filter binding) and an action whose request body cannot be sampled
 * are skipped: the functional tier covers them. Authenticated and forbidden access is covered end to end by the
 * generated functional
 * test.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ActionControllerSliceTestEmitter
 * @since  0.9.0
 */
final class ReactiveActionControllerSliceTestEmitter {

    /** Field name of the autowired {@code WebTestClient}. */
    private static final String CLIENT_FIELD = "webTestClient";

    /** Local-variable name of the expected command. */
    private static final String COMMAND_VAR = "expected";

    /** Codegen template stubbing the use case to answer an empty publisher. */
    private static final String STUB_EMPTY = "$T.given($N.invoke($T.any())).willReturn($T.toFlow($T.empty()))";

    private ReactiveActionControllerSliceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the reactive action controller slice test, or {@code null} when no action is slice-testable.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    static @Nullable JavaFile emit(
        final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        final ActionNaming naming = new ActionNaming(metadata);
        final List<ActionDescriptor> served = servedActions(metadata);
        final List<ActionDescriptor> testable = served.stream().filter(action -> isTestable(metadata, action)).toList();

        if (testable.isEmpty()) {

            return null;
        }
        final ClassName controller
            = ClassName.get(metadata.packageName(), ReactiveActionControllerGenerator.controllerSimpleName(metadata));
        final TypeSpec.Builder typeBuilder = TypeSpec
            .classBuilder(metadata.entitySimpleName() + ActionControllerSliceTestEmitter.IT_SUFFIX)
            .addJavadoc("Reactive controller-slice integration test for {@link $T}'s business actions.\n", controller)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.WEB_FLUX_TEST)
                .addMember("controllers", "$T.class", controller)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.INTEGRATION, profile);
        typeBuilder.addField(FieldSpec.builder(SpringTestClassNames.WEB_TEST_CLIENT, CLIENT_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.AUTOWIRED)
            .build());

        for (final ActionDescriptor action: served) {

            typeBuilder
                .addField(FieldSpec.builder(naming.useCaseType(action), useCaseField(naming, action), Modifier.PRIVATE)
                    .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
                    .build());
        }

        for (final ActionDescriptor action: testable) {

            typeBuilder.addMethod(testMethod(metadata, naming, action));
        }
        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static List<ActionDescriptor> servedActions(final EntityMetadata metadata) {

        return metadata.actions().actions().stream().filter(action -> !isTransitionBacked(metadata, action)).toList();
    }

    private static boolean isTransitionBacked(final EntityMetadata metadata, final ActionDescriptor action) {

        if (!metadata.hasStateMachine()) {

            return false;
        }

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (action.methodName().equals(transition.methodName())) {

                return true;
            }
        }
        return false;
    }

    private static boolean isTestable(final EntityMetadata metadata, final ActionDescriptor action) {

        final boolean idSampleable
            = !action.operatesOnTarget() || ActionSampleLiteral.idPath(metadata.boxedIdType()) != null;

        return !action.isBulk() && idSampleable && ActionControllerSliceTestEmitter.isSampleable(action);
    }

    private static String useCaseField(final ActionNaming naming, final ActionDescriptor action) {

        return NamingConventions.decapitalize(naming.useCaseType(action).simpleName());
    }

    private static
        MethodSpec testMethod(final EntityMetadata metadata, final ActionNaming naming, final ActionDescriptor action) {

        final String useCase = useCaseField(naming, action);
        final MethodSpec.Builder method = MethodSpec
            .methodBuilder("should" + NamingConventions.capitalize(action.methodName()) + "BindAndInvokeItsUseCase")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S",
                    action.methodName() + " endpoint binds its request and invokes its use case")
                .build());
        method.addStatement("final $T $L = new $T($L)", naming.commandType(action), COMMAND_VAR,
            naming.commandType(action), commandArguments(metadata, action));
        method.addStatement(STUB_EMPTY, SpringTestClassNames.BDD_MOCKITO, useCase, SpringTestClassNames.BDD_MOCKITO,
            ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO);
        method.addStatement("$N.method($T.$L).uri($S)$L.exchange().$L", CLIENT_FIELD, SpringTestClassNames.HTTP_METHOD,
            verb(action), uri(metadata, action), body(action), expectedStatus(action));
        method.addStatement("$T.then($N).should().invoke($L)", SpringTestClassNames.BDD_MOCKITO, useCase, COMMAND_VAR);
        return method.build();
    }

    private static CodeBlock commandArguments(final EntityMetadata metadata, final ActionDescriptor action) {

        final List<CodeBlock> arguments = new ArrayList<>();

        if (action.operatesOnTarget()) {

            arguments.add(ActionSampleLiteral.idValue(metadata.boxedIdType()));
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(ActionSampleLiteral.javaValue(parameter.type(), parameter.name()));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private static CodeBlock body(final ActionDescriptor action) {

        if (action.parameters().isEmpty()) {

            return CodeBlock.of("");
        }
        final String json = ActionSliceRequestEmitter.requestBody(action);

        return CodeBlock.of(".contentType($T.APPLICATION_JSON).bodyValue($S)", SpringTestClassNames.MEDIA_TYPE, json);
    }

    private static CodeBlock expectedStatus(final ActionDescriptor action) {

        if (action.shape() == ActionShape.VOID) {

            return CodeBlock.of("expectStatus().isNoContent()");
        }
        return CodeBlock.of("expectStatus().is2xxSuccessful()");
    }

    private static String verb(final ActionDescriptor action) {

        return action.httpMethod().toUpperCase(Locale.ROOT);
    }

    private static String uri(final EntityMetadata metadata, final ActionDescriptor action) {

        if (action.operatesOnTarget()) {

            return metadata.restPath()
                + "/"
                + ActionSampleLiteral.idPath(metadata.boxedIdType())
                + "/"
                + action.pathSegment();
        }
        return metadata.restPath() + "/" + action.pathSegment();
    }
}
