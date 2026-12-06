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

package dev.daymor.ultimanexus.jvm.processor.java.spring.export;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Weaves the {@code @Export} download endpoints into a generated controller.
 *
 * <p>
 * When the entity carries {@code @Export}, the controller implements
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.export.MvcControllerExport}
 * and carries one {@code GET /export.<format>} mapping per declared format.
 * The controller injects the entity's read port, an {@code ExportColumns}
 * resolver, and one {@code ExportPort} per format; the accessors wire them
 * to the seam, which reproduces the list query and streams each row through
 * the selected renderer. When the entity carries no {@code @Export}, nothing
 * is emitted and the generated controller is unchanged.
 * </p>
 *
 * {@snippet :
 * ExportControllerSupport.addExportEndpoints(builder, metadata, exportConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportConfig
 * @since  0.9.0
 */
@Internal
public final class ExportControllerSupport {

    /** Field name of the injected {@code ExportPort} list. */
    private static final String PORTS_FIELD = "exportPorts";

    /** Field name of the injected {@code ExportColumns} resolver. */
    private static final String COLUMNS_FIELD = "exportColumns";

    /** Field name of the injected read port. */
    private static final String READ_PORT_FIELD = "exportReadPort";

    /** The query parameter name shared by the export mappings. */
    private static final String QUERY_PARAM = "query";

    /** The model variable the row mapper reads getters from. */
    private static final String ROW_MODEL = "model";

    /** The property variable the row mapper switches on. */
    private static final String ROW_PROPERTY = "property";

    /** The annotation-member name binding a mapping path. */
    private static final String VALUE = "value";

    private ExportControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds the export superinterface, injected collaborators, accessors, and
     * per-format mappings when the entity declares {@code @Export}.
     *
     * @param builder      the controller class builder.
     * @param metadata     the entity metadata.
     * @param exportConfig the resolved export configuration.
     */
    public static void addExportEndpoints(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ExportConfig exportConfig) {

        if (!exportConfig.isEnabled()) {

            return;
        }
        final ClassName model = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();

        builder
            .addSuperinterface(ParameterizedTypeName.get(SpringExportClassNames.MVC_CONTROLLER_EXPORT, idType, model));

        // The injected read port, column resolver, and port list are added by the
        // shared ControllerCollaboratorResolver, so the @WebMvcTest slice mocks
        // exactly the beans the controller declares. This support only weaves the
        // export superinterface, accessors, and download endpoints on top.
        builder.addMethod(exportPortAccessor());
        builder.addMethod(exportColumnsAccessor(metadata, exportConfig));
        builder.addMethod(exportRowsAccessor(metadata, model, idType, exportConfig));
        addFormatMappings(builder, exportConfig, model);
    }

    private static MethodSpec exportPortAccessor() {

        return MethodSpec.methodBuilder("exportPort")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringExportClassNames.EXPORT_PORT)
            .addParameter(ParameterSpec.builder(SpringExportClassNames.EXPORT_FORMAT, "format")
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(
                "return $N.stream().filter(port -> port.format() == format).findFirst()"
                    + ".orElseThrow(() -> new $T($S + format))",
                PORTS_FIELD, ClassName.get(IllegalArgumentException.class), "no export port registered for format: ")
            .build();
    }

    private static MethodSpec exportColumnsAccessor(final EntityMetadata metadata, final ExportConfig exportConfig) {

        return MethodSpec.methodBuilder(COLUMNS_FIELD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringExportClassNames.EXPORT_COLUMN))
            .addStatement("return $N.resolve($T.class, $L)", COLUMNS_FIELD, DomainTypes.responseOf(metadata),
                fieldListLiteral(metadata, exportConfig))
            .build();
    }

    private static MethodSpec exportRowsAccessor(
        final EntityMetadata metadata, final ClassName model, final TypeName idType, final ExportConfig exportConfig) {

        final ParameterizedTypeName queryType = ParameterizedTypeName.get(SpringExportClassNames.FIND_ALL_QUERY, model);
        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(SpringExportClassNames.PAGED_EXPORT_ROWS, idType, model);

        final MethodSpec.Builder accessor = MethodSpec.methodBuilder("exportRows")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(queryType, QUERY_PARAM).addModifiers(Modifier.FINAL).build());

        if (exportConfig.hasRowLimit()) {

            return accessor
                .addStatement("return new $T<>($N, $N, $L, $LL)", SpringExportClassNames.PAGED_EXPORT_ROWS,
                    READ_PORT_FIELD, QUERY_PARAM, rowMapper(metadata, model), exportConfig.maxRows())
                .build();
        }
        return accessor
            .addStatement("return new $T<>($N, $N, $L)", SpringExportClassNames.PAGED_EXPORT_ROWS, READ_PORT_FIELD,
                QUERY_PARAM, rowMapper(metadata, model))
            .build();
    }

    private static
        void addFormatMappings(final TypeSpec.Builder builder, final ExportConfig exportConfig, final ClassName model) {

        for (final ExportFormat format: exportConfig.formats()) {

            builder.addMethod(formatMapping(format, model));
        }
    }

    private static MethodSpec formatMapping(final ExportFormat format, final ClassName model) {

        final ParameterizedTypeName responseType = ParameterizedTypeName.get(SpringExportClassNames.RESPONSE_ENTITY,
            SpringExportClassNames.STREAMING_RESPONSE_BODY);
        final ParameterizedTypeName queryType = ParameterizedTypeName.get(SpringExportClassNames.FIND_ALL_QUERY, model);

        // Locale.ROOT: the generated method name must not vary with the build
        // machine's locale — a Turkish default lowercases 'I' to a dotless 'ı'.
        return MethodSpec.methodBuilder("export" + NamingConventions.capitalize(format.name().toLowerCase(Locale.ROOT)))
            .addAnnotation(AnnotationSpec.builder(SpringExportClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", "/export." + extension(format))
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(responseType)
            .addParameter(ParameterSpec.builder(queryType, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return export($T.$L, $N)", SpringExportClassNames.EXPORT_FORMAT, format.name(), QUERY_PARAM)
            .build();
    }

    private static CodeBlock rowMapper(final EntityMetadata metadata, final ClassName model) {

        final CodeBlock.Builder mapper
            = CodeBlock.builder().add("$N -> $N -> switch ($N) {\n", ROW_MODEL, ROW_PROPERTY, ROW_PROPERTY).indent();

        for (final PropertyDescriptor property: metadata.properties()) {

            mapper.add("case $S -> $N.$L();\n", property.fieldName(), ROW_MODEL,
                DomainTypes.readAccessor(metadata, model, property.fieldName(), property.type()));
        }
        return mapper.add("default -> null;\n").unindent().add("}").build();
    }

    private static CodeBlock fieldListLiteral(final EntityMetadata metadata, final ExportConfig exportConfig) {

        final List<String> fields = exportedFields(metadata, exportConfig);
        final CodeBlock.Builder literal = CodeBlock.builder().add("$T.of(", ClassName.get(List.class));

        for (int i = 0; i < fields.size(); i++) {

            if (i > 0) {

                literal.add(", ");
            }
            literal.add("$S", fields.get(i));
        }
        return literal.add(")").build();
    }

    private static List<String> exportedFields(final EntityMetadata metadata, final ExportConfig exportConfig) {

        if (!exportConfig.fields().isEmpty()) {

            return exportConfig.fields();
        }
        final List<String> fields = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            fields.add(property.fieldName());
        }
        return fields;
    }

    private static String extension(final ExportFormat format) {

        return switch (format) {

            case CSV -> "csv";
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
        };
    }
}
