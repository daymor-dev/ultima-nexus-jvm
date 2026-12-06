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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the REST-bound input-adapter bean for one business action —
 * {@code {Entity}{Verb}InputAdapter}.
 *
 * <p>
 * The bean implements {@code InputAdapterAction} with its incoming wire
 * type fixed to the action's command (the controller assembles the
 * command from the path id and request body before invoking), so the
 * input pipeline is the identity {@code Adaptable}. The output pipeline
 * maps the action's domain result to an HTTP response: {@code 200 OK} with
 * the body for a self-mutation or query, {@code 201 Created} with a
 * {@code Location} header for a static factory (which produces a new
 * resource), and {@code 204 No Content} for a void action.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionInputAdapterGenerator {

    /** Path template for the {@code Location} URI of a created resource. */
    private static final String ID_PATH = "/{id}";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The action this adapter drives. */
    private final ActionDescriptor action;

    /** The shared naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** The wildcard {@code ResponseEntity<?>} response type. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Creates an input-adapter generator for one action.
     *
     * @param metadata      the entity metadata.
     * @param action        the action to drive.
     * @param naming        the shared naming helper.
     * @param processorName the canonical processor name.
     */
    public ActionInputAdapterGenerator(
        final EntityMetadata metadata, final ActionDescriptor action, final ActionNaming naming,
        final String processorName) {

        this.metadata = metadata;
        this.action = action;
        this.naming = naming;
        this.processorName = processorName;
        this.responseEntityWildcard
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Generates the input-adapter bean as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName commandType = naming.commandType(action);
        final TypeName resultType = resultType();
        final ClassName useCaseType = naming.useCaseType(action);
        final String useCaseField = NamingConventions.decapitalize(useCaseType.simpleName());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(naming.inputAdapterType(action).simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(ParameterizedTypeName.get(ActionClassNames.INPUT_ADAPTER_ACTION, commandType,
                commandType, resultType, responseEntityWildcard))
            .addField(FieldSpec.builder(useCaseType, useCaseField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(useCaseType, useCaseField).addModifiers(Modifier.FINAL).build())
                .addStatement("this.$N = $N", useCaseField, useCaseField)
                .build())
            .addMethod(getInvocable(commandType, resultType, useCaseField))
            .addMethod(inputAdapters(commandType))
            .addMethod(outputAdapters(resultType));

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private TypeName resultType() {

        return switch (action.shape()) {

            case SELF_MUTATION, STATIC_FACTORY -> DomainTypes.domainOf(metadata);
            case VOID -> ClassName.get(Void.class);
            case QUERY, STATIC_QUERY -> action.returnType().box();
            case BULK_MUTATION
                -> ParameterizedTypeName.get(ActionClassNames.BULK_RESULT, DomainTypes.domainOf(metadata));
        };
    }

    private static
        MethodSpec getInvocable(final ClassName commandType, final TypeName resultType, final String useCaseField) {

        return MethodSpec.methodBuilder("getInvocable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ActionClassNames.INVOCABLE, commandType, resultType))
            .addStatement("return $N", useCaseField)
            .build();
    }

    private MethodSpec inputAdapters(final ClassName commandType) {

        return MethodSpec.methodBuilder("actionInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, commandType, commandType, responseEntityWildcard))
            .addStatement("return $T.identity()", SpringClassNames.ADAPTABLE)
            .build();
    }

    private MethodSpec outputAdapters(final TypeName resultType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("actionOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, resultType, responseEntityWildcard,
                responseEntityWildcard));

        switch (action.shape()) {

            case VOID -> method.addStatement("return $T.noContentNoStore()", SpringClassNames.RESPONSE_ENTITY_ADAPTER);
            case STATIC_FACTORY -> method.addStatement(
                "return $T.created(entity -> $T.fromController($T.class).path($S).buildAndExpand(entity.getId())"
                    + ".toUri())",
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.MVC_URI_COMPONENTS_BUILDER,
                naming.controllerType(), ID_PATH);
            case BULK_MUTATION -> method.addStatement("return $T.from(result -> $T.ok($T.shape(result, $T.FULL)))",
                SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY, ActionClassNames.BULK_RESPONSE_SHAPER,
                ActionClassNames.BULK_RETURN_REPRESENTATION);
            default -> method.addStatement("return $T.ok()", SpringClassNames.RESPONSE_ENTITY_ADAPTER);
        }
        return method.build();
    }
}
