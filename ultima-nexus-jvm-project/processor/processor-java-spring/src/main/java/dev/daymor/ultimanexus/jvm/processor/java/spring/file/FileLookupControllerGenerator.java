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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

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

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Generates the {@code {Entity}FileLookupController}, which lists the attachments of many owners in one request.
 *
 * <p>
 * Resolving the file id of each row of a list through {@code GET /{id}/<name>} costs one request per row. This
 * controller answers {@code GET <parent>/<name>/by-owners?ownerIds=a&ownerIds=b} with every listed owner's files as
 * {@code StoredFile} rows, each labelled with its {@code ownerId}, so a client resolves a page of rows in one
 * request. It delegates to the {@code list} endpoint of the attachment's own sub-resource controller, so a
 * single-file, derived or deduplicating attachment lists exactly what its per-owner listing lists, on the servlet
 * and the reactive stack alike. More than {@value #MAXIMUM_OWNERS} owners in one request is a 400, and an owner
 * with no files contributes no row.
 * </p>
 *
 * <p>
 * For an entity declaring an owner or a tenant scope, the delegated listing refuses a row the caller cannot read, or
 * that belongs to another tenant, exactly as it refuses a missing one, and this controller turns that refusal into
 * no rows: an owner the caller cannot read contributes what a missing owner contributes, nothing, and the answer
 * never tells the two apart.
 * </p>
 *
 * {@snippet :
 *
 * var gen = new FileLookupControllerGenerator(config, false);
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileSubResourceControllerGenerator
 * @since  0.9.0
 */
public final class FileLookupControllerGenerator {

    /** The most owners one request may name. */
    public static final int MAXIMUM_OWNERS = 500;

    /** The path segment, below the attachment's own, that selects the many-owner listing. */
    public static final String PATH_SEGMENT = "by-owners";

    /** The query parameter naming the owners. */
    public static final String OWNER_IDS_PARAM = "ownerIds";

    /** The name suffix of the generated controller. */
    private static final String LOOKUP_SUFFIX = "FileLookupController";

    /** The name suffix of the controller delegated to. */
    private static final String SUB_RESOURCE_SUFFIX = "FileSubResourceController";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The guard refusing too many owners. */
    private static final String OVER_CAP = "if ($N.size() > $N)";

    /** The delegate field name. */
    private static final String FILES_FIELD = "files";

    /** The helper listing an owner's files, or none when the owner is out of the caller's reach. */
    private static final String LISTED = "listedOrNone";

    /** The helper's owner parameter. */
    private static final String OWNER_ID = "ownerId";

    /** The cap constant name. */
    private static final String CAP_FIELD = "MAXIMUM_OWNERS";

    /** The refusal message when the cap is exceeded. */
    private static final String TOO_MANY = "At most " + MAXIMUM_OWNERS + " owners per request";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** Whether the generated controller answers a Flux rather than a List. */
    private final boolean reactive;

    /**
     * Creates a generator.
     *
     * @param config   the attachment's controller configuration.
     * @param reactive whether the stack is reactive.
     */
    public FileLookupControllerGenerator(final FileControllerGeneratorConfig config, final boolean reactive) {

        this.config = config;
        this.reactive = reactive;
    }

    /**
     * Generates the controller.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName delegate = ClassName.get(config.packageName(), config.entitySimpleName() + SUB_RESOURCE_SUFFIX);
        final String path = config.parentRestPath() + "/" + config.pathSegment() + "/" + PATH_SEGMENT;

        final MethodSpec constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(delegate, FILES_FIELD)
            .addStatement("this.$N = $N", FILES_FIELD, FILES_FIELD)
            .build();

        final TypeSpec.Builder type = TypeSpec.classBuilder(config.entitySimpleName() + LOOKUP_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.REST_CONTROLLER)
            .addAnnotation(
                AnnotationSpec.builder(SpringFileClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", path).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(FieldSpec.builder(int.class, CAP_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$L", MAXIMUM_OWNERS)
                .build())
            .addField(FieldSpec.builder(delegate, FILES_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor)
            .addMethod(listByOwners());

        if (config.rows().scoped() && !reactive) {

            type.addMethod(listedOrNone());
        }

        return JavaFile.builder(config.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    // The delegated listing reads the row narrowed to the caller first; a row out of reach is refused like a missing
    // one, and contributes what a missing one contributes.
    private MethodSpec listedOrNone() {

        return MethodSpec.methodBuilder(LISTED)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.STORED_FILE))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), OWNER_ID).addModifiers(Modifier.FINAL).build())
            .beginControlFlow("try")
            .addStatement("return $N.list($N)", FILES_FIELD, OWNER_ID)
            .nextControlFlow("catch (final $T outOfReach)", SpringFileClassNames.NOT_FOUND_EXCEPTION)
            .addStatement("return $T.of()", List.class)
            .endControlFlow()
            .build();
    }

    private CodeBlock reactiveListing() {

        if (config.rows().scoped()) {

            return CodeBlock.of("$L.onErrorResume($T.class, outOfReach -> $T.empty())", delegatedListing(),
                SpringFileClassNames.NOT_FOUND_EXCEPTION, ReactorClassNames.FLUX);
        }
        return delegatedListing();
    }

    private CodeBlock blockingListing() {

        if (config.rows().scoped()) {

            return CodeBlock.of("$N(id)", LISTED);
        }
        return delegatedListing();
    }

    private static CodeBlock delegatedListing() {

        return CodeBlock.of("$N.list(id)", FILES_FIELD);
    }

    private MethodSpec listByOwners() {

        final ClassName requestParam = ClassName.get(SpringFileClassNames.Packages.SPRING_WEB_BIND, "RequestParam");
        final MethodSpec.Builder method = MethodSpec.methodBuilder("listByOwners")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.GET_MAPPING)
            .addParameter(
                ParameterSpec
                    .builder(ParameterizedTypeName.get(ClassName.get(List.class), config.ownerIdType().box()),
                        OWNER_IDS_PARAM)
                    .addAnnotation(requestParam)
                    .build());

        if (reactive) {

            return method.returns(ParameterizedTypeName.get(ReactorClassNames.FLUX, SpringFileClassNames.STORED_FILE))
                .beginControlFlow(OVER_CAP, OWNER_IDS_PARAM, CAP_FIELD)
                .addStatement("return $T.error(new $T($T.BAD_REQUEST, $S))", ReactorClassNames.FLUX,
                    SpringFileClassNames.RESPONSE_STATUS_EXCEPTION, SpringFileClassNames.HTTP_STATUS, TOO_MANY)
                .endControlFlow()
                .addStatement(
                    "return $T.fromIterable($N.stream().distinct().toList())\n"
                        + "    .concatMap(id -> $L.map(file -> file.ownedBy($T.valueOf(id))))",
                    ReactorClassNames.FLUX, OWNER_IDS_PARAM, reactiveListing(), String.class)
                .build();
        }
        return method.returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.STORED_FILE))
            .beginControlFlow(OVER_CAP, OWNER_IDS_PARAM, CAP_FIELD)
            .addStatement("throw new $T($T.BAD_REQUEST, $S)", SpringFileClassNames.RESPONSE_STATUS_EXCEPTION,
                SpringFileClassNames.HTTP_STATUS, TOO_MANY)
            .endControlFlow()
            .addStatement("return $N.stream().distinct()\n"
                + "    .flatMap(id -> $L.stream().map(file -> file.ownedBy($T.valueOf(id))))\n"
                + "    .toList()", OWNER_IDS_PARAM, blockingListing(), String.class)
            .build();
    }
}
