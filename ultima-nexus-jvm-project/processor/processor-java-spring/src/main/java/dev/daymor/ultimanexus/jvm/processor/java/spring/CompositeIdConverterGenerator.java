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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates a Spring {@code Converter<String, {Entity}Id>} for a
 * composite-key entity so the generated controller's {@code @PathVariable}
 * binds the composite identity from the request path.
 *
 * <p>
 * A composite primary key is mapped as a JPA {@code @EmbeddedId} on the
 * generated entity, and the controller's read / update / delete endpoints
 * carry the composite-key type as their {@code @PathVariable}. Spring
 * cannot bind a path {@link String} to a multi-field embeddable on its
 * own, so this generator emits a {@code @Component}-annotated converter
 * (auto-detected by Spring MVC and registered on the default
 * {@code ConversionService}) that splits a single delimiter-joined path
 * segment ({@code JP:KANTO}) and coerces each part to its declared
 * component type before invoking the composite-key constructor.
 * </p>
 *
 * {@snippet :
 * // For RegionSetting(@CompositeKey String country, @CompositeKey String region, String value):
 * // GET /region-settings/JP:KANTO -> new RegionSettingId("JP", "KANTO")
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CompositeIdConverterGenerator {

    /** The delimiter joining composite-key components in a single path segment. */
    public static final String PATH_DELIMITER = ":";

    /** The generated converter class suffix appended to the {@code {Entity}Id} type name. */
    private static final String CONVERTER_SUFFIX = "Converter";

    /** Spring's {@code Converter} functional interface. */
    private static final ClassName CONVERTER
        = ClassName.get("org.springframework.core.convert.converter", CONVERTER_SUFFIX);

    /** {@code CursorIdCodec} — flattens an {@code @EmbeddedId} keyset value for cursor-token encoding. */
    private static final ClassName CURSOR_ID_CODEC
        = ClassName.get(SpringClassNames.REPO_PAGINATION_PACKAGE, "CursorIdCodec");

    /** {@code CursorIdCodecHolder} — per-entity registry of {@code @EmbeddedId} cursor codecs. */
    private static final ClassName CURSOR_ID_CODEC_HOLDER
        = ClassName.get(SpringClassNames.REPO_PAGINATION_PACKAGE, "CursorIdCodecHolder");

    /** The source-string parameter name. */
    private static final String SOURCE_PARAM = "source";

    /** The split-parts local variable name. */
    private static final String PARTS_VAR = "parts";

    /** The package holding the generated converter (the entity's package). */
    private final String packageName;

    /** The composite-key class name ({@code {Entity}Id}). */
    private final ClassName idType;

    /** The generated entity class name ({@code {Entity}Entity}). */
    private final ClassName entityType;

    /** The ordered composite-key components (field name plus type). */
    private final List<ComponentSpec> components;

    /**
     * Whether the embeddable id is a strongly-typed record (accessor
     * {@code value()}) rather than a multi-component composite-key class
     * (accessors {@code getValue()}).
     */
    private final boolean stronglyTyped;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a converter generator for an {@code @EmbeddedId} entity.
     *
     * @param packageName   the package to emit the converter into.
     * @param idType        the embeddable-key class name.
     * @param entityType    the generated entity class name.
     * @param components    the ordered key components.
     * @param stronglyTyped whether the embeddable is a strongly-typed
     *                      record (record-style accessors) rather than a
     *                      composite-key class (getter-style accessors).
     * @param processorName the canonical invoking-processor name.
     */
    public CompositeIdConverterGenerator(
        final String packageName, final ClassName idType, final ClassName entityType,
        final List<ComponentSpec> components, final boolean stronglyTyped, final String processorName) {

        this.packageName = packageName;
        this.idType = idType;
        this.entityType = entityType;
        this.components = List.copyOf(components);
        this.stronglyTyped = stronglyTyped;
        this.processorName = processorName;
    }

    /**
     * Generates the {@code Converter<String, {Entity}Id>} source file.
     *
     * @return the generated converter {@link JavaFile}.
     */
    public JavaFile generate() {

        final ParameterizedTypeName converterType
            = ParameterizedTypeName.get(CONVERTER, ClassName.get(String.class), idType);
        final TypeSpec converter = TypeSpec.classBuilder(idType.simpleName() + CONVERTER_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addSuperinterface(converterType)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addStaticBlock(cursorCodecRegistration())
            .addMethod(convertMethod())
            .build();
        return JavaFile.builder(packageName, converter).skipJavaLangImports(true).build();
    }

    private CodeBlock cursorCodecRegistration() {

        return CodeBlock.builder()
            .addStatement("$T.register($T.class, $T.of($T.class, $T.of($L), $L, $L))", CURSOR_ID_CODEC_HOLDER,
                entityType, CURSOR_ID_CODEC, idType, List.class, componentPathLiterals(), flattenLambda(),
                inflateLambda())
            .build();
    }

    private CodeBlock componentPathLiterals() {

        final CodeBlock.Builder paths = CodeBlock.builder();

        for (int index = 0; index < components.size(); index++) {

            if (index > 0) {

                paths.add(", ");
            }
            paths.add("$S", componentPath(components.get(index)));
        }
        return paths.build();
    }

    private CodeBlock flattenLambda() {

        final CodeBlock.Builder entries = CodeBlock.builder();

        for (int index = 0; index < components.size(); index++) {

            if (index > 0) {

                entries.add(", ");
            }
            final ComponentSpec component = components.get(index);
            entries.add("$S, embeddable.$L()", componentPath(component), accessorName(component.fieldName()));
        }
        return CodeBlock.of("id -> { final $T embeddable = ($T) id; return $T.of($L); }", idType, idType, Map.class,
            entries.build());
    }

    private CodeBlock inflateLambda() {

        final CodeBlock.Builder args = CodeBlock.builder();

        for (int index = 0; index < components.size(); index++) {

            if (index > 0) {

                args.add(", ");
            }
            final ComponentSpec component = components.get(index);
            args.add("($T) scalars.get($S)", boxed(component.type()), componentPath(component));
        }
        return CodeBlock.of("scalars -> new $T($L)", idType, args.build());
    }

    private static String componentPath(final ComponentSpec component) {

        return "id." + component.fieldName();
    }

    private String accessorName(final String fieldName) {

        if (stronglyTyped) {

            return fieldName;
        }
        return "get" + NamingConventions.capitalize(fieldName);
    }

    private static TypeName boxed(final TypeName type) {

        if (type.isPrimitive()) {

            return type.box();
        }
        return type;
    }

    private MethodSpec convertMethod() {

        final CodeBlock.Builder body = CodeBlock.builder();
        body.addStatement("final $T[] $L = $L.split($S, -1)", String.class, PARTS_VAR, SOURCE_PARAM, PATH_DELIMITER);
        body.beginControlFlow("if ($L.length != $L)", PARTS_VAR, components.size());
        body.addStatement("throw new $T($S + $L + $S)", IllegalArgumentException.class,
            "Composite key requires "
                + components.size()
                + " '"
                + PATH_DELIMITER
                + "'-separated path segments but got ",
            PARTS_VAR + ".length", " — expected the form " + pathTemplate());
        body.endControlFlow();
        body.addStatement("return new $T($L)", idType, coercedArguments());
        return MethodSpec.methodBuilder("convert")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addParameter(String.class, SOURCE_PARAM, Modifier.FINAL)
            .addCode(body.build())
            .build();
    }

    private String pathTemplate() {

        final StringBuilder template = new StringBuilder();

        for (int index = 0; index < components.size(); index++) {

            if (index > 0) {

                template.append(PATH_DELIMITER);
            }
            template.append('{').append(components.get(index).fieldName()).append('}');
        }
        return template.toString();
    }

    private CodeBlock coercedArguments() {

        final CodeBlock.Builder args = CodeBlock.builder();

        for (int index = 0; index < components.size(); index++) {

            if (index > 0) {

                args.add(", ");
            }
            args.add(coerce(components.get(index).type(), index));
        }
        return args.build();
    }

    private CodeBlock coerce(final TypeName type, final int index) {

        final String part = PARTS_VAR + "[" + index + "]";
        TypeName boxed = type;

        if (type.isPrimitive()) {

            boxed = type.box();
        }

        if (boxed.equals(ClassName.get(String.class))) {

            return CodeBlock.of("$L", part);
        }

        if (boxed.equals(ClassName.get(UUID.class))) {

            return CodeBlock.of("$T.fromString($L)", UUID.class, part);
        }
        return CodeBlock.of("$T.valueOf($L)", boxed, part);
    }

    /**
     * A single composite-key component as the converter needs it: the
     * field name and its JavaPoet type.
     *
     * @param  fieldName the component field name.
     * @param  type      the component type.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record ComponentSpec(String fieldName, TypeName type) {}
}
