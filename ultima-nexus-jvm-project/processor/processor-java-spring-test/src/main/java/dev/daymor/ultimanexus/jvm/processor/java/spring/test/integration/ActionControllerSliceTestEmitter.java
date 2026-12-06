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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits {@code {Entity}ActionControllerIT} — a {@code @WebMvcTest} slice
 * of the generated {@code {Entity}Controller} that asserts each business
 * action endpoint's web binding (path, HTTP method, status code) with
 * every controller collaborator supplied as a {@code @MockitoBean}.
 *
 * <p>
 * The slice scaffold — annotations, {@code MockMvc} and one mock per
 * controller collaborator — comes from {@code ControllerSliceScaffold}, which
 * resolves the collaborators the same way the controller generator does.
 * The slice runs with the security filter chain disabled
 * ({@code @AutoConfigureMockMvc(addFilters = false)}): it verifies the
 * routing layer, while authenticated / forbidden action access is covered
 * end-to-end by the generated functional test.
 * </p>
 *
 * <p>
 * One {@code @Test} is emitted per sampleable non-bulk action: it stubs
 * the action's input adapter to return the shape's success status and
 * asserts the endpoint binds and returns it. A bulk action (query-string
 * filter binding) and an action whose request body cannot be sampled are
 * skipped — covered by the functional tier.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionControllerSliceTestEmitter {

    /** The class-name suffix. */
    static final String IT_SUFFIX = "ActionControllerIT";

    private ActionControllerSliceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the action controller-slice integration test, or
     * {@code null} when no action is slice-testable or the entity exposes
     * no REST input.
     *
     * <p>
     * A blocking entity gets a {@code @WebMvcTest} slice driven through
     * {@code MockMvc}; a reactive entity gets the {@code @WebFluxTest} peer
     * emitted by {@link ReactiveActionControllerSliceTestEmitter}.
     * </p>
     *
     * @param  element       the entity source element, used to resolve the
     *                       {@code NONE}-vs-other DTO mode that selects the
     *                       boundary-model and HATEOAS DTO-mapper names
     * @param  metadata      the entity metadata
     * @param  flags         the resolved controller surface flags
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    public static @Nullable JavaFile emit(
        final SourceType element, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final String processorName, final GenerateTestsConfig.TestProfileConfig profile) {

        if (metadata.adapterPlan().hasReactiveRestInput()) {

            return ReactiveActionControllerSliceTestEmitter.emit(metadata, processorName, profile);
        }
        final List<ActionDescriptor> actions = testableActions(metadata);

        if (actions.isEmpty() || !metadata.adapterPlan().hasRestInput()) {

            return null;
        }
        final ControllerSliceScaffold scaffold = ControllerSliceScaffold.of(element, metadata, flags);
        final TypeSpec.Builder typeBuilder = scaffold.sliceClass(metadata.entitySimpleName() + IT_SUFFIX, CodeBlock
            .of("Controller-slice integration test for {@link $T}'s business actions.\n", scaffold.controllerType()),
            processorName, profile);

        for (final ActionDescriptor action: actions) {

            typeBuilder.addMethod(testMethod(metadata, action));
        }
        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static MethodSpec testMethod(final EntityMetadata metadata, final ActionDescriptor action) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(testMethodName(action))
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addException(Exception.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S", displayName(action))
                .build());

        ActionSliceRequestEmitter.emit(method, metadata, action);
        return method.build();
    }

    private static String testMethodName(final ActionDescriptor action) {

        return "should" + NamingConventions.capitalize(action.methodName()) + "BindAndReturnExpectedStatus";
    }

    private static String displayName(final ActionDescriptor action) {

        return action.methodName() + " endpoint binds and returns its " + shapeLabel(action.shape()) + " status";
    }

    private static String shapeLabel(final ActionShape shape) {

        return switch (shape) {

            case SELF_MUTATION -> "self-mutation";
            case QUERY -> "query";
            case VOID -> "void";
            case STATIC_FACTORY -> "static-factory";
            case STATIC_QUERY -> "static-query";
            case BULK_MUTATION -> "bulk-mutation";
        };
    }

    private static List<ActionDescriptor> testableActions(final EntityMetadata metadata) {

        return metadata.actions()
            .actions()
            .stream()
            .filter(action -> !action.isBulk())
            .filter(ActionControllerSliceTestEmitter::isSampleable)
            .toList();
    }

    static boolean isSampleable(final ActionDescriptor action) {

        return action.parameters().stream().allMatch(parameter -> ActionSampleLiteral.isSampleable(parameter.type()));
    }
}
