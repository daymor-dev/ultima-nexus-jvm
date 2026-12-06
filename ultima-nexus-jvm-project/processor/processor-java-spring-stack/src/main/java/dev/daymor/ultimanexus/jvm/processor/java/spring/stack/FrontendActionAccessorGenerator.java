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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

/**
 * Emits the client-bound {@code {Entity}FrontendActionAccessor} for an
 * action-declaring entity's generated Vaadin frontend.
 *
 * <p>
 * The accessor implements the neutral {@code FrontendActionAccessor} seam over the
 * generated typed client: {@code availableActions()} returns the renderable
 * business-action names, and {@code invoke(id, action)} switches on the name and
 * calls the client's per-action method. Only no-argument actions that operate on a
 * single target row are surfaced — parameterised, bulk, and static actions are not
 * buttonable and a state-machine transition is driven through the transition seam
 * instead, so a transition-backed action is excluded here. The reusable list view
 * drives actions through this seam without knowing the client type.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new FrontendActionAccessorGenerator(metadata, "proc.Name", clientType, "pkg.frontend",
 *     "WidgetFrontendActionAccessor").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendActionAccessorGenerator {

    /** The transport field name. */
    private static final String TRANSPORT_FIELD = "transport";

    /** {@code @Generated} value member name. */
    private static final String VALUE = "value";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The generated typed-client type the accessor delegates to. */
    private final ClassName clientType;

    /** The target package of the generated accessor. */
    private final String packageName;

    /** The simple name of the generated accessor. */
    private final String simpleName;

    /**
     * Creates an action-accessor generator.
     *
     * @param metadata      the entity metadata
     * @param processorName the originating processor name
     * @param clientType    the generated typed-client type
     * @param packageName   the target package
     * @param simpleName    the accessor simple name
     */
    public FrontendActionAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final ClassName clientType, final String packageName,
        final String simpleName) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.clientType = clientType;
        this.packageName = packageName;
        this.simpleName = simpleName;
    }

    /**
     * Returns whether the given entity declares at least one renderable business
     * action — a no-argument, single-target action that is not a state-machine
     * transition.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when an action can be surfaced as a row button
     */
    public static boolean hasRenderableActions(final EntityMetadata metadata) {

        return !renderableActionNames(metadata).isEmpty();
    }

    /**
     * Generates the action-accessor file.
     *
     * @return the generated file
     */
    public JavaFile generate() {

        final TypeName idType = metadata.boxedIdType();

        final TypeSpec type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_ACTION_ACCESSOR, idType.box()))
            .addField(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(constructor())
            .addMethod(availableActions())
            .addMethod(invoke(idType))
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.FINAL)
            .addStatement("this.$N = $N", TRANSPORT_FIELD, TRANSPORT_FIELD)
            .build();
    }

    private MethodSpec availableActions() {

        final CodeBlock.Builder actions = CodeBlock.builder().add("$T.of(", FrontendClassNames.LIST);
        boolean first = true;

        for (final ActionDescriptor action: renderableActions(metadata)) {

            if (!first) {

                actions.add(", ");
            }
            actions.add(uiAction(action));
            first = false;
        }
        actions.add(")");

        return MethodSpec.methodBuilder("availableActions")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.UI_ACTION))
            .addStatement("return $L", actions.build())
            .build();
    }

    // A business action carries no route of its own — a renderer reaches it through the accessor
    // by operation id, which is why the target route is null while the id is the method name.
    private static CodeBlock uiAction(final ActionDescriptor action) {

        final ActionPresentation presentation = action.presentation();
        final String flag = presentation.flagOrNull();
        final CodeBlock flagLiteral;

        if (flag == null) {

            flagLiteral = CodeBlock.of("null");
        } else {

            flagLiteral = CodeBlock.of("$S", flag);
        }

        return CodeBlock.of("new $T($S, $T.SUBMIT, null, $S, $L, $L)", FrontendClassNames.UI_ACTION,
            presentation.labelOr(FrontendViewModel.labelOf(action.methodName())), FrontendClassNames.UI_ACTION_KIND,
            action.methodName(), presentation.confirm(), flagLiteral);
    }

    private MethodSpec invoke(final TypeName idType) {

        final CodeBlock.Builder body = CodeBlock.builder().beginControlFlow("switch (action)");

        for (final String action: renderableActionNames(metadata)) {

            body.addStatement("case $S -> new $T($N).$L(id)", action, clientType, TRANSPORT_FIELD, action);
        }
        body.addStatement("default -> throw new $T($S + action)", ClassName.get(IllegalArgumentException.class),
            "Unknown action: ");
        body.endControlFlow();

        return MethodSpec.methodBuilder("invoke")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType.box(), "id", Modifier.FINAL)
            .addParameter(ClassName.get(String.class), "action", Modifier.FINAL)
            .addCode(body.build())
            .build();
    }

    private static List<String> renderableActionNames(final EntityMetadata metadata) {

        final List<String> names = new ArrayList<>();

        for (final ActionDescriptor action: renderableActions(metadata)) {

            names.add(action.methodName());
        }
        return List.copyOf(names);
    }

    private static List<ActionDescriptor> renderableActions(final EntityMetadata metadata) {

        if (!metadata.hasActions()) {

            return List.of();
        }
        final Set<String> transitionMethods = transitionMethodNames(metadata);
        final List<ActionDescriptor> renderable = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (isRenderable(action, transitionMethods)) {

                renderable.add(action);
            }
        }
        return List.copyOf(renderable);
    }

    // An action the entity asked not to render keeps its endpoint and its input port; only the
    // generated control disappears, which is what makes @UiAction(rendered = false) a presentation
    // decision rather than a way to remove the action.
    private static boolean isRenderable(final ActionDescriptor action, final Set<String> transitionMethods) {

        return action.presentation().rendered()
            && action.operatesOnTarget()
            && action.parameters().isEmpty()
            && !transitionMethods.contains(action.methodName());
    }

    private static Set<String> transitionMethodNames(final EntityMetadata metadata) {

        if (!metadata.hasStateMachine()) {

            return Set.of();
        }
        final Set<String> methods = new LinkedHashSet<>();

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            final String methodName = transition.methodName();

            if (methodName != null && !methodName.isEmpty()) {

                methods.add(methodName);
            }
        }
        return methods;
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
