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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.DefaultResponseCodeRegistry;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTOpenApiStatusMatrixTest} template-method overrides
 * on a generated {@code {Entity}FT} for an entity whose controller is
 * documented in the OpenAPI spec.
 *
 * <p>
 * For every CRUD operation the entity exposes, the generator computes
 * the framework's documented HTTP status set the exact same way the
 * controller weaver does — through {@link DefaultResponseCodeRegistry}
 * fed an {@link OperationDescriptor} built from the entity's surface
 * flags — and emits it as a {@code "<METHOD> <path>" -> [statuses]}
 * matrix the mixin asserts against the live {@code /v3/api-docs}. The
 * matrix is a containment contract, so role / field gating that adds a
 * {@code 403} does not break it. The emitter conservatively reports no
 * gating and a mutable entity (their {@code 403} / {@code 405} entries
 * are extra, not asserted), and reports etag support and security from
 * the flags that carry them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OpenApiStatusMatrixAccessMethods {

    /** By-id sub-path appended to the collection path. */
    private static final String BY_ID_SUFFIX = "/{id}";

    /** Bulk sub-path appended to the collection path. */
    private static final String BULK_SUFFIX = "/bulk";

    /** Path springdoc serves the OpenAPI JSON spec on. */
    private static final String OPENAPI_SPEC_PATH = "/v3/api-docs";

    /** {@code GET} method key prefix. */
    private static final String GET = "GET ";

    /** {@code POST} method key prefix. */
    private static final String POST = "POST ";

    /** {@code PUT} method key prefix. */
    private static final String PUT = "PUT ";

    /** {@code DELETE} method key prefix. */
    private static final String DELETE = "DELETE ";

    private OpenApiStatusMatrixAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the status-matrix suite applies: the OpenAPI
     * starter is on the test classpath and the entity exposes at least
     * one read operation whose tag the suite can anchor on.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags) {

        return flags.classpath().openapi() && flags.reads().hasFindById();
    }

    /**
     * Adds the status-matrix override hooks to the builder when the
     * suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(flags)) {

            return;
        }
        final String collectionPath = EmitterSupport.apiPath(metadata.restPath());
        final String byIdPath = collectionPath + BY_ID_SUFFIX;

        typeBuilder.addMethod(stringMethod("getStatusMatrixTagName", resolveTagName(metadata)));
        typeBuilder.addMethod(stringMethod("getStatusMatrixTagPath", byIdPath));
        typeBuilder.addMethod(expectedMatrixMethod(collectionPath, byIdPath, flags));
        typeBuilder.addMethod(parseSpecMethod());
    }

    private static String resolveTagName(final EntityMetadata metadata) {

        return metadata.apiMeta().tags().stream().findFirst().orElseGet(metadata::entitySimpleName);
    }

    private static MethodSpec parseSpecMethod() {

        return MethodSpec.methodBuilder("parseOpenApiStatusSpec")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.SWAGGER_OPEN_API)
            .addStatement("final String spec = requestClient().get().uri($S).exchange().expectStatus().isOk()"
                + ".expectBody(String.class).returnResult().getResponseBody()", OPENAPI_SPEC_PATH)
            .addStatement("return $T.parse(spec)", SpringTestClassNames.FT_OPENAPI_SPECS)
            .build();
    }

    private static MethodSpec expectedMatrixMethod(
        final String collectionPath, final String byIdPath, final ControllerSurfaceFlags flags) {

        final ParameterizedTypeName listOfString
            = ParameterizedTypeName.get(ClassName.get(List.class), ClassName.get(String.class));
        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class), listOfString);

        final List<CodeBlock> entries = matrixEntries(collectionPath, byIdPath, flags);
        final CodeBlock body = CodeBlock.join(entries, ", ");

        return MethodSpec.methodBuilder("getExpectedStatusMatrix")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("return $T.ofEntries($L)", Map.class, body)
            .build();
    }

    private static List<CodeBlock> matrixEntries(
        final String collectionPath, final String byIdPath, final ControllerSurfaceFlags flags) {

        final boolean etag = flags.contract().isVersioned() || flags.contract().isAuditable();
        final boolean secured = flags.contract().isSecured();
        final List<CodeBlock> entries = new ArrayList<>();

        if (flags.reads().hasFindById()) {

            entries.add(entry(GET + byIdPath,
                new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, etag, secured, false, false)));
        }

        if (flags.writes().hasSave()) {

            entries.add(entry(POST + collectionPath,
                new OperationDescriptor(OperationKind.SAVE, false, true, false, secured, false, false)));
        }

        if (flags.writes().hasUpdateById()) {

            entries.add(entry(PUT + byIdPath,
                new OperationDescriptor(OperationKind.UPDATE, true, true, etag, secured, false, false)));
        }

        if (flags.writes().hasDeleteById()) {

            entries.add(entry(DELETE + byIdPath,
                new OperationDescriptor(OperationKind.DELETE_BY_ID, true, false, etag, secured, false, false)));
        }
        addBulkEntries(entries, collectionPath, flags, secured);
        return entries;
    }

    private static void addBulkEntries(
        final List<CodeBlock> entries, final String collectionPath, final ControllerSurfaceFlags flags,
        final boolean secured) {

        if (flags.bulk().hasBulkSave()) {

            entries.add(entry(POST + collectionPath + BULK_SUFFIX,
                new OperationDescriptor(OperationKind.SAVE_ALL, false, true, false, secured, false, false)));
        }

        if (flags.bulk().hasBulkDeleteByIds()) {

            entries.add(entry(DELETE + collectionPath + BULK_SUFFIX,
                new OperationDescriptor(OperationKind.DELETE_ALL_BY_ID, false, false, false, secured, false, false)));
        }

        if (flags.bulk().hasFilteredDelete()) {

            entries.add(entry(DELETE + collectionPath,
                new OperationDescriptor(OperationKind.DELETE_FILTERED, false, false, false, secured, false, false)));
        }
    }

    private static CodeBlock entry(final String key, final OperationDescriptor descriptor) {

        final List<String> statuses = statusesFor(descriptor);
        final CodeBlock values
            = CodeBlock.join(statuses.stream().map(status -> CodeBlock.of("$S", status)).toList(), ", ");
        return CodeBlock.of("$T.entry($S, $T.of($L))", Map.class, key, List.class, values);
    }

    private static List<String> statusesFor(final OperationDescriptor descriptor) {

        final List<String> statuses = new ArrayList<>();

        for (final ResponseCode code: DefaultResponseCodeRegistry.INSTANCE.codesFor(descriptor)) {

            statuses.add(Integer.toString(code.status()));
        }
        return statuses;
    }

    private static MethodSpec stringMethod(final String name, final String value) {

        return FtOverrideMethods.stringReturn(name, value);
    }
}
