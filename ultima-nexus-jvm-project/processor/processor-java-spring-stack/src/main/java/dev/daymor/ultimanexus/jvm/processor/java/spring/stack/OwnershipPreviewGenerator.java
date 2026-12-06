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
import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits the preview surface of an entity whose {@code @ReadGrant} declares a preview: the {@code {Entity}Preview}
 * record and the controller answering {@code GET {path}/previews} and {@code GET {path}/{id}/preview}.
 *
 * <p>
 * The record holds the identifier and the preview fields and nothing else, so a field outside the preview has no
 * place on the wire. The controller does not go through the entity's ordinary reads, whose filters, sorts and
 * relationship expansions could be used to probe a hidden field: it asks the ownership previews for the rows the
 * caller may preview and builds the record from the values the store returned.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> files = OwnershipPreviewGenerator.generate(metadata, true, "proc.Name");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReadGrantResolver
 * @since  0.9.0
 */
final class OwnershipPreviewGenerator {

    /** The generated record's name suffix. */
    static final String PREVIEW_SUFFIX = "Preview";

    /** The generated controller's name suffix. */
    static final String CONTROLLER_SUFFIX = "PreviewController";

    /** The security-contract package holding the runtime types. */
    private static final String CONTRACT = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The runtime row a preview is built from. */
    private static final ClassName ROW = ClassName.get(CONTRACT, "OwnershipPreviewRow");

    /** The runtime registry of declared policies. */
    private static final ClassName REGISTRY = ClassName.get(CONTRACT, "OwnershipRegistry");

    /** The runtime policy record. */
    private static final ClassName POLICY = ClassName.get(CONTRACT, "OwnershipPolicy");

    /** The blocking previews. */
    private static final ClassName PREVIEWS = ClassName.get(CONTRACT, "OwnershipPreviews");

    /** The reactive previews. */
    private static final ClassName REACTIVE_PREVIEWS = ClassName.get(CONTRACT, "ReactiveOwnershipPreviews");

    /** The Flow to Flux bridge. */
    private static final ClassName REACTOR_FLOW
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow", "ReactorFlow");

    /** The Spring web annotation package. */
    private static final String WEB_BIND = "org.springframework.web.bind.annotation";

    /** The {@code ResponseEntity} type. */
    private static final ClassName RESPONSE_ENTITY = ClassName.get("org.springframework.http", "ResponseEntity");

    /** The Reactor package. */
    private static final String REACTOR = "reactor.core.publisher";

    /** The Reactor {@code Mono}. */
    private static final ClassName MONO = ClassName.get(REACTOR, "Mono");

    /** The Reactor {@code Flux}. */
    private static final ClassName FLUX = ClassName.get(REACTOR, "Flux");

    /** The preview list sub-path and method name. */
    private static final String PREVIEWS_PATH = "/previews";

    /** The single-preview method name. */
    private static final String PREVIEW_METHOD = "preview";

    /** The single-preview sub-path. */
    private static final String PREVIEW_PATH = "/{id}/preview";

    /** The generated source indent. */
    private static final String INDENT = "    ";

    /** The field assignment format. */
    private static final String ASSIGN = "this.$N = $N";

    /** The mapping annotation of the read endpoints. */
    private static final ClassName GET_MAPPING = ClassName.get(WEB_BIND, "GetMapping");

    /** The {@code @Generated.value} and mapping attribute name. */
    private static final String VALUE = "value";

    /** The registry field and constructor parameter. */
    private static final String REGISTRY_FIELD = "registry";

    /** The previews field and constructor parameter. */
    private static final String PREVIEWS_FIELD = "previews";

    /** The converter method building the record from a row. */
    private static final String CONVERT = "toPreview";

    private OwnershipPreviewGenerator() {

        // Not instantiable
    }

    /**
     * Whether the entity has a preview surface: a preview is declared on a direct owner and the entity is served
     * over REST.
     *
     * @param  metadata the owned entity.
     * @return          {@code true} when the record and the controller are generated.
     */
    static boolean served(final EntityMetadata metadata) {

        return metadata.ownership().enabled()
            && !metadata.ownership().derived()
            && metadata.ownership().hasPreview()
            && (metadata.adapterPlan().hasReactiveRestInput() || metadata.adapterPlan().hasRestInput());
    }

    /**
     * The generated preview record, next to the entity's response record.
     *
     * @param  metadata the owned entity.
     * @return          the record's name.
     */
    static ClassName previewType(final EntityMetadata metadata) {

        return ClassName.get(DomainTypes.responseOf(metadata).packageName(),
            metadata.entitySimpleName() + PREVIEW_SUFFIX);
    }

    /**
     * Emits the controller.
     *
     * @param  metadata      the owned entity.
     * @param  fields        the previewed properties, in declaration order.
     * @param  reactive      whether the entity is served over WebFlux.
     * @param  processorName the value of {@code @Generated}.
     * @return               the controller.
     */
    static JavaFile controller(
        final EntityMetadata metadata, final List<String> fields, final boolean reactive, final String processorName) {

        return controllerOf(metadata, previewedProperties(metadata, fields), reactive, processorName);
    }

    /**
     * The properties of the entity named by the preview fields, in the order they are declared.
     *
     * @param  metadata the owned entity.
     * @param  fields   the previewed property names.
     * @return          the descriptors.
     */
    static List<PropertyDescriptor> previewedProperties(final EntityMetadata metadata, final List<String> fields) {

        final List<PropertyDescriptor> found = new ArrayList<>();

        for (final String field: fields) {

            metadata.properties()
                .stream()
                .filter(property -> property.fieldName().equals(field))
                .findFirst()
                .ifPresent(found::add);
        }
        return found;
    }

    /**
     * Renders the {@code {Entity}Preview} record. Records are rendered by hand: the framework's JavaPoet has no
     * record type.
     *
     * @param  metadata      the owned entity.
     * @param  fields        the previewed properties, in declaration order.
     * @param  processorName the value of {@code @Generated}.
     * @return               the source.
     */
    static String renderRecord(final EntityMetadata metadata, final List<String> fields, final String processorName) {

        final List<String> components = new ArrayList<>();
        components.add(metadata.idType() + " id");

        for (final PropertyDescriptor field: previewedProperties(metadata, fields)) {

            components.add(componentType(field) + ' ' + field.fieldName());
        }
        return "package "
            + previewType(metadata).packageName()
            + ";\n\n@javax.annotation.processing.Generated(\""
            + processorName
            + "\")\npublic record "
            + previewType(metadata).simpleName()
            + "(\n    "
            + String.join(",\n    ", components)
            + ") {}\n";
    }

    // A type-use annotation sits on the simple name of a qualified type: java.lang.@Nullable String.
    private static String componentType(final PropertyDescriptor field) {

        if (field.isNullable() && field.type() instanceof ClassName qualified) {

            return qualified.packageName()
                + ".@org.jspecify.annotations.Nullable "
                + String.join(".", qualified.simpleNames());
        }
        return field.type().toString();
    }

    private static JavaFile controllerOf(
        final EntityMetadata metadata, final List<PropertyDescriptor> fields, final boolean reactive,
        final String processorName) {

        final ClassName preview = previewType(metadata);
        final ClassName previewsType;

        if (reactive) {

            previewsType = REACTIVE_PREVIEWS;
        } else {

            previewsType = PREVIEWS;
        }
        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + CONTROLLER_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ClassName.get(WEB_BIND, "RestController"))
            .addAnnotation(AnnotationSpec.builder(ClassName.get(WEB_BIND, "RequestMapping"))
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(REGISTRY, REGISTRY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(previewsType, PREVIEWS_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(REGISTRY, REGISTRY_FIELD)
                .addParameter(previewsType, PREVIEWS_FIELD)
                .addStatement(ASSIGN, REGISTRY_FIELD, REGISTRY_FIELD)
                .addStatement(ASSIGN, PREVIEWS_FIELD, PREVIEWS_FIELD)
                .build())
            .addMethod(resolvedPolicy(metadata))
            .addMethod(converter(metadata, preview, fields));

        if (reactive) {

            type.addMethod(reactiveList(preview)).addMethod(reactiveFind(metadata, preview));
        } else {

            type.addMethod(blockingList(preview)).addMethod(blockingFind(metadata, preview));
        }
        return JavaFile.builder(metadata.packageName(), type.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private static MethodSpec resolvedPolicy(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("resolvedPolicy")
            .addModifiers(Modifier.PRIVATE)
            .returns(POLICY)
            .addStatement("return $N.policyFor($S).orElseThrow(() -> new $T($S))", REGISTRY_FIELD,
                metadata.entitySimpleName(), IllegalStateException.class,
                "No ownership policy is registered for " + metadata.entitySimpleName())
            .build();
    }

    private static MethodSpec converter(
        final EntityMetadata metadata, final ClassName preview, final List<PropertyDescriptor> fields) {

        final CodeBlock.Builder arguments = CodeBlock.builder().add("row.id($T.class)", metadata.idType().box());
        int index = 0;

        for (final PropertyDescriptor field: fields) {

            arguments.add(", $L", CodeBlock.of("row.value($L, $T.class)", index, erasure(field.type())));
            index++;
        }
        return MethodSpec.methodBuilder(CONVERT)
            .addModifiers(Modifier.PRIVATE)
            .returns(preview)
            .addParameter(ROW, "row")
            .addStatement("return new $T($L)", preview, arguments.build())
            .build();
    }

    private static TypeName erasure(final TypeName type) {

        if (type instanceof ParameterizedTypeName parameterized) {

            return parameterized.rawType;
        }
        return type.box();
    }

    private static MethodSpec blockingList(final ClassName preview) {

        return MethodSpec.methodBuilder(PREVIEWS_FIELD)
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", PREVIEWS_PATH).build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), preview))
            .addStatement("return $N.list(resolvedPolicy()).stream().map(this::$N).toList()", PREVIEWS_FIELD, CONVERT)
            .build();
    }

    private static MethodSpec blockingFind(final EntityMetadata metadata, final ClassName preview) {

        return MethodSpec.methodBuilder(PREVIEW_METHOD)
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", PREVIEW_PATH).build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(RESPONSE_ENTITY, preview))
            .addParameter(idParameter(metadata))
            .addStatement(
                "return $N.find(resolvedPolicy(), id).map(this::$N).map($T::ok)"
                    + ".orElseGet(() -> $T.notFound().<$T>build())",
                PREVIEWS_FIELD, CONVERT, RESPONSE_ENTITY, RESPONSE_ENTITY, preview)
            .build();
    }

    private static MethodSpec reactiveList(final ClassName preview) {

        return MethodSpec.methodBuilder(PREVIEWS_FIELD)
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", PREVIEWS_PATH).build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FLUX, preview))
            .addStatement("return $T.<$T>defer(() -> $T.toFlux($N.list(resolvedPolicy()))).map(this::$N)", FLUX, ROW,
                REACTOR_FLOW, PREVIEWS_FIELD, CONVERT)
            .build();
    }

    private static MethodSpec reactiveFind(final EntityMetadata metadata, final ClassName preview) {

        return MethodSpec.methodBuilder(PREVIEW_METHOD)
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", PREVIEW_PATH).build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(MONO, ParameterizedTypeName.get(RESPONSE_ENTITY, preview)))
            .addParameter(idParameter(metadata))
            .addStatement(
                "return $T.<$T>defer(() -> $T.toFlux($N.find(resolvedPolicy(), id)))"
                    + ".next().map(this::$N).map($T::ok).defaultIfEmpty($T.notFound().<$T>build())",
                FLUX, ROW, REACTOR_FLOW, PREVIEWS_FIELD, CONVERT, RESPONSE_ENTITY, RESPONSE_ENTITY, preview)
            .build();
    }

    private static ParameterSpec idParameter(final EntityMetadata metadata) {

        return ParameterSpec.builder(metadata.idType(), "id")
            .addAnnotation(ClassName.get(WEB_BIND, "PathVariable"))
            .build();
    }
}
