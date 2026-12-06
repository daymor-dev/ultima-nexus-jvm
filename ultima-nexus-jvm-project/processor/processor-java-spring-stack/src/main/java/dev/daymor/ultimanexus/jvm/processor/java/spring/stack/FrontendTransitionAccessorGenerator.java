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

/**
 * Emits the client-bound {@code {Entity}FrontendTransitionAccessor} for a
 * state-machine entity's generated Vaadin frontend.
 *
 * <p>
 * The accessor implements the neutral {@code FrontendTransitionAccessor} seam
 * over the generated typed client: {@code availableTransitions(id)} delegates to
 * the client's same-named method, and {@code fire(id, event)} switches on the
 * event name and calls the client's per-event method (each state-machine event
 * has a matching client method). The reusable list view drives lifecycle
 * transitions through this seam without knowing the client type. Extracted from
 * {@link FrontendViewGenerator} so that generator stays within its method-count
 * budget.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new FrontendTransitionAccessorGenerator(metadata, "proc.Name", clientType, "pkg.frontend",
 *     "OrderFrontendTransitionAccessor").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendTransitionAccessorGenerator {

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
     * Creates a transition-accessor generator.
     *
     * @param metadata      the entity metadata
     * @param processorName the originating processor name
     * @param clientType    the generated typed-client type
     * @param packageName   the target package
     * @param simpleName    the accessor simple name
     */
    public FrontendTransitionAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final ClassName clientType, final String packageName,
        final String simpleName) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.clientType = clientType;
        this.packageName = packageName;
        this.simpleName = simpleName;
    }

    /**
     * Generates the transition-accessor file.
     *
     * @return the generated file
     */
    public JavaFile generate() {

        final TypeName idType = metadata.boxedIdType();

        final TypeSpec type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_TRANSITION_ACCESSOR, idType.box()))
            .addField(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(constructor())
            .addMethod(availableTransitions(idType))
            .addMethod(fire(idType))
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

    private MethodSpec availableTransitions(final TypeName idType) {

        return MethodSpec.methodBuilder("availableTransitions")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, ClassName.get(String.class)))
            .addParameter(idType.box(), "id", Modifier.FINAL)
            .addStatement("return new $T($N).availableTransitions(id)", clientType, TRANSPORT_FIELD)
            .build();
    }

    private MethodSpec fire(final TypeName idType) {

        final CodeBlock.Builder body = CodeBlock.builder().beginControlFlow("switch (event)");

        for (final String event: metadata.stateMachine().events()) {

            body.addStatement("case $S -> new $T($N).$L(id)", event, clientType, TRANSPORT_FIELD, event);
        }
        body.addStatement("default -> throw new $T($S + event)", ClassName.get(IllegalArgumentException.class),
            "Unknown transition: ");
        body.endControlFlow();

        return MethodSpec.methodBuilder("fire")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType.box(), "id", Modifier.FINAL)
            .addParameter(ClassName.get(String.class), "event", Modifier.FINAL)
            .addCode(body.build())
            .build();
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
