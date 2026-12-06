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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * Generates the {@code {Entity}Client} — a type-safe HTTP client for an
 * entity's generated REST API.
 *
 * <p>
 * Emitted when the entity carries {@code @GenerateClient}. The client depends
 * only on the vendor-neutral {@code ClientTransport}, so it runs against the
 * Spring {@code RestClient} transport inside a monorepo application and the JDK
 * {@code HttpClient} transport in a standalone consumer alike. It lands in the
 * entity's {@code .client} sub-package and exposes one method per generated
 * endpoint — taking and returning the entity's generated request and response
 * DTOs — built from the backend-neutral {@link ClientOperationDescriptor} model
 * so the emission never re-walks the controller decision tree.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new TypedClientGenerator(metadata, "proc.Name", "companies", "", queryConfig, projectionConfig,
 *     storeFileConfigs).generate();
 *
 * // Produces:
 * // public final class CompanyClient {
 * // private final ClientTransport transport;
 * // public CompanyResponse findById(final UUID id) {
 * // final ClientResponse response = transport.send(ClientRequest
 * // .builder(ClientMethod.GET, "companies", "/{id}").pathVariable("id", id)
 * // .responseType(CompanyResponse.class).build());
 * // return (CompanyResponse) response.body();
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
public final class TypedClientGenerator {

    /** The client sub-package the generated client lands in. */
    private static final String CLIENT_SUBPACKAGE = ".client";

    /** The generated client class-name suffix. */
    private static final String CLIENT_SUFFIX = "Client";

    /** The injected transport field name. */
    private static final String TRANSPORT_FIELD = "transport";

    /** The local response variable name. */
    private static final String RESPONSE_VAR = "response";

    /** The resource-root path template. */
    private static final String ROOT_PATH = "/";

    /** The annotation {@code value} member name. */
    private static final String VALUE = "value";

    /** The not-found status a HEAD existence check reads as {@code false}. */
    private static final String NOT_FOUND = "404";

    /** Entity metadata supplying names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Logical service name the client's calls target. */
    private final String service;

    /** Base path the request paths are appended to, or empty for the derived REST path. */
    private final String basePath;

    /** Query configuration supplying the typed-filter component shape. */
    private final QueryConfig queryConfig;

    /** Projection configuration supplying the entity's named projections. */
    private final ProjectionConfig projectionConfig;

    /** What the client offers beyond the entity's own CRUD surface. */
    private final ClientCapabilities capabilities;

    /**
     * Creates a generator for the entity's typed client.
     *
     * @param metadata         the entity metadata.
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}.
     * @param service          the logical service name.
     * @param basePath         the base-path override, or empty to use the
     *                         derived REST path.
     * @param queryConfig      the resolved query configuration for the entity's
     *                         typed filter.
     * @param projectionConfig the resolved projection configuration for the
     *                         entity's named projections.
     * @param storeFileConfigs the resolved store-file configurations gating the
     *                         entity's file-attachment methods.
     */
    public TypedClientGenerator(
        final EntityMetadata metadata, final String processorName, final String service, final String basePath,
        final QueryConfig queryConfig, final ProjectionConfig projectionConfig,
        final StoreFileConfigs storeFileConfigs) {

        this(metadata, processorName, service, basePath, queryConfig, projectionConfig,
            ClientCapabilities.ofStoreFiles(storeFileConfigs));
    }

    /**
     * Creates a generator whose client also offers the entity's downloads and
     * audit trail.
     *
     * @param metadata           the entity metadata.
     * @param processorName      the canonical processor name for
     *                           {@code @Generated}.
     * @param service            the logical service name.
     * @param basePath           the base-path override, or empty to use the
     *                           derived REST path.
     * @param queryConfig        the resolved query configuration for the entity's
     *                           typed filter.
     * @param projectionConfig   the resolved projection configuration for the
     *                           entity's named projections.
     * @param clientCapabilities what the client offers beyond the entity's
     *                           own CRUD surface.
     */
    public TypedClientGenerator(
        final EntityMetadata metadata, final String processorName, final String service, final String basePath,
        final QueryConfig queryConfig, final ProjectionConfig projectionConfig,
        final ClientCapabilities clientCapabilities) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.service = service;
        this.basePath = basePath;
        this.queryConfig = queryConfig;
        this.projectionConfig = projectionConfig;
        this.capabilities = clientCapabilities;
    }

    /**
     * Generates the typed-client source file.
     *
     * @return the generated client file.
     */
    public JavaFile generate() {

        final List<ClientOperationDescriptor> operations
            = ClientOperationPlanner.plan(metadata, queryConfig, projectionConfig, capabilities);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + CLIENT_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addField(transportField())
            .addMethod(constructor());

        for (final ClientOperationDescriptor operation: operations) {

            // A reference is skipped because the JVM transport has no notion of resolving a request without
            // sending it, and a server-side caller has no component that would fetch the address itself.
            if (operation.kind() != ClientOperationKind.REFERENCE
                && !ClientOperationPlanner.isCollectionOperation(operation.methodName())) {

                builder.addMethod(clientMethod(operation));
            }
        }
        new ClientListMethods(metadata, service, basePath, BackendFilterShapes.servableOn(queryConfig, metadata))
            .appendTo(builder);

        for (final ClientOperationDescriptor operation: ClientChildrenEditorPlanner.plan(metadata)) {

            builder.addMethod(clientMethod(operation));
        }

        for (final ClientRenditionVariants variants: ClientRenditionVariants.of(capabilities.storeFiles())) {

            builder.addType(variants.javaEnum());
        }

        return JavaFile.builder(metadata.packageName() + CLIENT_SUBPACKAGE, builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private static FieldSpec transportField() {

        return FieldSpec.builder(ClientClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    private static MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(ClientClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", TRANSPORT_FIELD, TRANSPORT_FIELD)
            .build();
    }

    private MethodSpec clientMethod(final ClientOperationDescriptor operation) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(operation.methodName())
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType(operation));

        if (operation.elementType() != null || operation.responseType() instanceof ParameterizedTypeName) {

            method.addAnnotation(
                AnnotationSpec.builder(SuppressWarnings.class).addMember(VALUE, "$S", "unchecked").build());
        }

        for (final ClientParameter parameter: operation.pathParameters()) {

            method.addParameter(parameterSpec(parameter));
        }
        addQueryParameters(method, operation);
        final TypeName requestBodyType = operation.requestBodyType();

        if (requestBodyType != null) {

            method.addParameter(ParameterSpec.builder(requestBodyType, "body").addModifiers(Modifier.FINAL).build());
        }
        method.addCode(sendBlock(operation));
        return method.build();
    }

    private static void addQueryParameters(final MethodSpec.Builder method, final ClientOperationDescriptor operation) {

        final Set<String> declared = new LinkedHashSet<>();

        for (final ClientParameter parameter: operation.queryParameters()) {

            if (parameter.isAccessor()) {

                if (declared.add(parameter.accessorParameter())) {

                    method.addParameter(accessorSourceSpec(parameter));
                }
            } else if (declared.add(parameter.name())) {

                method.addParameter(parameterSpec(parameter));
            }
        }
    }

    private static ParameterSpec parameterSpec(final ClientParameter parameter) {

        return ParameterSpec.builder(parameter.type(), parameter.name()).addModifiers(Modifier.FINAL).build();
    }

    private static ParameterSpec accessorSourceSpec(final ClientParameter parameter) {

        return ParameterSpec.builder(parameter.type(), parameter.accessorParameter())
            .addModifiers(Modifier.FINAL)
            .build();
    }

    private static boolean isList(final TypeName type) {

        return type instanceof final ParameterizedTypeName parameterized
            && ClassName.get(List.class).equals(parameterized.rawType);
    }

    private CodeBlock sendBlock(final ClientOperationDescriptor operation) {

        final CodeBlock.Builder request = CodeBlock.builder()
            .add("$T.builder($T.$L, $S, $S)", ClientClassNames.CLIENT_REQUEST, ClientClassNames.CLIENT_METHOD,
                operation.method(), service, pathOf(operation));

        for (final ClientParameter parameter: operation.pathParameters()) {

            request.add(".pathVariable($S, $N)", parameter.wireName(), parameter.name());
        }

        for (final ClientParameter parameter: operation.queryParameters()) {

            if (parameter.isAccessor()) {

                request.add(".queryParameter($S, $N.$N())", parameter.wireName(), parameter.accessorParameter(),
                    parameter.name());
            } else if (isList(parameter.type())) {

                request.add(".queryParameters($S, $N)", parameter.wireName(), parameter.name());
            } else {

                request.add(".queryParameter($S, $N)", parameter.wireName(), parameter.name());
            }
        }

        if (operation.requestBodyType() != null) {

            request.add(".body(body)");
        }
        final TypeName responseType = operation.responseType();

        if (responseType != null && !isExistenceCheck(operation)) {

            request.add(".responseType($T.class)", rawType(responseType));
        }
        final TypeName elementType = operation.elementType();

        if (elementType != null) {

            request.add(".elementType($T.class)", rawType(elementType));
        }
        request.add(".build()");
        return returnBlock(operation, request.build());
    }

    private CodeBlock returnBlock(final ClientOperationDescriptor operation, final CodeBlock request) {

        final TypeName responseType = operation.responseType();

        if (responseType == null) {

            return CodeBlock.builder().addStatement("$N.send($L)", TRANSPORT_FIELD, request).build();
        }

        if (isExistenceCheck(operation)) {

            return existenceBlock(request);
        }
        return CodeBlock.builder()
            .addStatement("final $T $N = $N.send($L)", ClientClassNames.CLIENT_RESPONSE, RESPONSE_VAR, TRANSPORT_FIELD,
                request)
            .addStatement("return ($T) $N.body()", returnType(operation), RESPONSE_VAR)
            .build();
    }

    private static CodeBlock existenceBlock(final CodeBlock request) {

        return CodeBlock.builder()
            .beginControlFlow("try")
            .addStatement("return $N.send($L).isSuccess()", TRANSPORT_FIELD, request)
            .nextControlFlow("catch (final $T exception)", ClientClassNames.CLIENT_EXCEPTION)
            .beginControlFlow("if ($T.valueOf($L).equals(exception.status()))", ClassName.get(Integer.class), NOT_FOUND)
            .addStatement("return false")
            .endControlFlow()
            .addStatement("throw exception")
            .endControlFlow()
            .build();
    }

    private static boolean isExistenceCheck(final ClientOperationDescriptor operation) {

        return TypeName.BOOLEAN.equals(operation.responseType());
    }

    private static TypeName returnType(final ClientOperationDescriptor operation) {

        final TypeName responseType = operation.responseType();

        if (responseType == null) {

            return TypeName.VOID;
        }
        final TypeName elementType = operation.elementType();

        if (elementType != null) {

            return ParameterizedTypeName.get((ClassName) rawType(responseType), elementType);
        }
        return responseType;
    }

    private static TypeName rawType(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterized.rawType;
        }
        return type;
    }

    private String pathOf(final ClientOperationDescriptor operation) {

        final String pathTemplate = operation.pathTemplate();

        if (operation.pathBase() == ClientPathBase.SERVICE) {

            return pathTemplate;
        }
        final String base = resourceBase();

        if (ROOT_PATH.equals(pathTemplate)) {

            return base;
        }
        return base + pathTemplate;
    }

    private String resourceBase() {

        if (basePath.isEmpty()) {

            return metadata.restPath();
        }
        return basePath;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
