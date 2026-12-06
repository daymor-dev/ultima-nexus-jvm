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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.Objects;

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

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportKind;

/**
 * Generates the {@code {Entity}GrpcService} — the service implementation
 * backing the entity's generated {@code .proto}.
 *
 * <p>
 * The implementation holds no use-case logic. Each procedure calls the
 * same input port the REST controller calls, so the two transports cannot
 * drift: a rule enforced in the service applies identically whichever one
 * the caller used.
 * </p>
 *
 * <p>
 * Over a DTO topology the procedures convert their messages to and from
 * the request and response records the REST controller binds, through the
 * same generated DTO mapper, so the topology's read-only and write-only
 * decisions hold on both transports — see {@link GrpcWireShape}.
 * </p>
 *
 * <p>
 * A procedure receiving a payload validates the body the REST controller
 * would validate, against the same groups, before the use case is called —
 * see {@link GrpcValidationGroups}.
 * </p>
 *
 * <p>
 * Every procedure body is wrapped so a framework exception reaches the
 * caller as the matching gRPC status rather than as an unhandled server
 * error — the transport-level equivalent of the REST exception handler.
 * </p>
 *
 * <p>
 * A {@code @Secured} entity's service also declares the roles each of its
 * procedures requires, so the host framework's security interceptor
 * enforces the same role matrix over gRPC as the filter chain does over
 * HTTP.
 * </p>
 *
 * {@snippet :
 *
 * GrpcServiceClassGenerator gen = new GrpcServiceClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcProtoRenderer
 * @since  0.9.0
 */
public final class GrpcServiceClassGenerator {

    /** Suffix of the generated service the procedures drive. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The configured bulk-limits field a batch procedure applies. */
    private static final String BULK_PROPERTIES_FIELD = "bulkProperties";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** Assigns a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** Opens the catch translating a synchronous failure into a status. */
    private static final String CATCH_FAILURE = "catch ($T failure)";

    /** Reports the caught failure as its classified gRPC status. */
    private static final String REPORT_FAILURE = "$N.onError($T.toStatusException(failure))";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /** Decides which procedures the contract publishes, so proto and service agree. */
    private final GrpcSurface surface;

    /** Contributes the host framework's component-registration annotation. */
    private final TransportBindingExtensions bindings;

    /** The names and shared fragments every procedure body is built from. */
    private final GrpcBodyContext context;

    /**
     * Creates a service generator for an entity without a DTO topology,
     * bound into no application framework.
     *
     * <p>
     * The emitted service is a plain class a caller instantiates
     * itself. Use {@link #GrpcServiceClassGenerator(EntityMetadata,
     * String, TransportBindingExtensions, BulkConfig, GrpcWireShape)} to
     * have the host framework register it as a component.
     * </p>
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public GrpcServiceClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, TransportBindingExtensions.empty(), BulkConfig.disabled(),
            GrpcWireShape.entity());
    }

    /**
     * Creates a service generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     * @param bindings      the host framework's transport bindings.
     * @param bulkConfig    the entity's resolved bulk configuration,
     *                      deciding whether the batch procedure is
     *                      published.
     * @param wire          the types the procedures convert their
     *                      messages to and from, as
     *                      {@link GrpcWireShapes#required} resolves them.
     */
    public GrpcServiceClassGenerator(
        final EntityMetadata metadata, final String processorName, final TransportBindingExtensions bindings,
        final BulkConfig bulkConfig, final GrpcWireShape wire) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.surface = new GrpcSurface(metadata, bulkConfig, wire);
        this.context = new GrpcBodyContext(surface);
    }

    /**
     * Generates the service implementation as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);

        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + GrpcNames.SERVICE_IMPL_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .superclass(GrpcNames.implBase(surface))
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(serviceType, GrpcBodyContext.SERVICE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        bindings.bindEndpoint(type, TransportKind.GRPC);
        GrpcAccessRulesEmitter.addTo(type, surface);
        addMapperFields(type);

        final boolean batches = surface.carries(GrpcOperation.SAVE_ALL);

        if (batches) {

            type.addField(FieldSpec
                .builder(GrpcClassNames.BULK_PROPERTIES, BULK_PROPERTIES_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        }

        if (GrpcBodyContext.acceptsPayload(surface)) {

            type.addField(
                FieldSpec
                    .builder(ProcessorClassNames.VALIDATOR, GrpcValidationGroups.VALIDATOR_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
        }

        for (final GrpcOperation operation: GrpcOperation.values()) {

            if (surface.carries(operation)) {

                type.addMethod(procedure(operation));
            }
        }
        addConversions(type, batches);
        type.addMethod(constructor(serviceType, batches));
        return JavaFile.builder(metadata.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    /**
     * Adds the DTO mapper — and on the reactive stack the entity mapper — a
     * service over a DTO topology converts through.
     *
     * @param type the service implementation being built.
     */
    private void addMapperFields(final TypeSpec.Builder type) {

        if (!surface.wire().mapped()) {

            return;
        }
        type.addField(
            FieldSpec
                .builder(GrpcWireAssembler.dtoMapperType(surface), GrpcWireAssembler.DTO_MAPPER_FIELD, Modifier.PRIVATE,
                    Modifier.FINAL)
                .build());

        if (surface.isReactive()) {

            type.addField(
                FieldSpec
                    .builder(GrpcWireAssembler.entityMapperType(surface), GrpcWireAssembler.ENTITY_MAPPER_FIELD,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
    }

    private void addConversions(final TypeSpec.Builder type, final boolean batches) {

        if (surface.wire().mapped()) {

            GrpcWireAssembler.addTo(type, surface);
            return;
        }
        GrpcModelAssembler.addToMessage(type, surface);

        if (batches) {

            GrpcModelAssembler.addToModel(type, surface);
        }
    }

    private MethodSpec procedure(final GrpcOperation operation) {

        final ClassName responseType = GrpcNames.responseType(surface, operation);
        final TypeName observerType = ParameterizedTypeName.get(GrpcClassNames.STREAM_OBSERVER, responseType);

        if (GrpcProtoRenderer.acceptsStream(operation)) {

            return batchProcedure(operation, responseType, observerType);
        }

        final MethodSpec.Builder method = MethodSpec.methodBuilder(GrpcNames.methodName(surface, operation))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(GrpcNames.requestType(surface, operation), GrpcBodyContext.REQUEST)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(observerType, GrpcBodyContext.OBSERVER).addModifiers(Modifier.FINAL).build());

        if (surface.isReactive()) {

            // The pump owns the publisher's own failures, but the setup before it — decoding the
            // identifier, assembling the model — still throws synchronously on this thread, and an
            // unguarded throw there reaches the caller as UNKNOWN instead of its classified status.
            method.beginControlFlow("try");
            GrpcReactiveBodyEmitter.append(method, operation, responseType, context);
            method.nextControlFlow(CATCH_FAILURE, RuntimeException.class)
                .addStatement(REPORT_FAILURE, GrpcBodyContext.OBSERVER, GrpcClassNames.GRPC_ERROR_MAPPER)
                .endControlFlow();
            return method.build();
        }
        method.beginControlFlow("try");
        appendBody(method, operation, responseType);
        method.addStatement("$N.onCompleted()", GrpcBodyContext.OBSERVER)
            .nextControlFlow(CATCH_FAILURE, RuntimeException.class)
            .addStatement(REPORT_FAILURE, GrpcBodyContext.OBSERVER, GrpcClassNames.GRPC_ERROR_MAPPER)
            .endControlFlow();
        return method.build();
    }

    /**
     * Emits the client-streaming batch procedure.
     *
     * <p>
     * A client-streaming procedure returns the observer gRPC feeds the
     * incoming rows to, rather than taking a request — so this signature
     * differs from every other procedure's. The collector holds the rows
     * until the caller half-closes, then applies the batch once, which is
     * what preserves the single-policy, single-transaction guarantee that
     * makes a bulk write more than a loop.
     * </p>
     *
     * @param  operation    the batch operation.
     * @param  responseType the outcome message.
     * @param  observerType the response observer's type.
     * @return              the generated procedure.
     */
    private MethodSpec batchProcedure(
        final GrpcOperation operation, final ClassName responseType, final TypeName observerType) {

        final ClassName requestType = GrpcNames.requestType(surface, operation);
        final ClassName modelType = surface.useCaseType();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(GrpcNames.methodName(surface, operation))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(GrpcClassNames.STREAM_OBSERVER, requestType))
            .addParameter(
                ParameterSpec.builder(observerType, GrpcBodyContext.OBSERVER).addModifiers(Modifier.FINAL).build());

        method.addCode(CodeBlock.builder()
            .add("return $T.collecting($N, rows -> {\n", GrpcClassNames.GRPC_BATCH_COLLECTOR, GrpcBodyContext.OBSERVER)
            .indent()
            .addStatement("final $T<$T> outcome = $N.saveAll(new $T<>(rows, null, null, null), $N.toBulkLimits())",
                GrpcClassNames.BULK_RESULT, modelType, GrpcBodyContext.SERVICE_FIELD, GrpcClassNames.BULK_REQUEST,
                BULK_PROPERTIES_FIELD)
            .addStatement("return $T.newBuilder().$N(outcome.successCount()).$N(outcome.failureCount()).build()",
                responseType, GrpcNames.setter(GrpcProtoRenderer.SUCCEEDED_FIELD, false),
                GrpcNames.setter(GrpcProtoRenderer.FAILED_FIELD, false))
            .unindent()
            .addStatement("}, $N -> $L)", GrpcBodyContext.REQUEST, context.modelOfRow(GrpcBodyContext.REQUEST))
            .build());
        return method.build();
    }

    private
        void appendBody(final MethodSpec.Builder method, final GrpcOperation operation, final ClassName responseType) {

        switch (operation) {

            case FIND_BY_ID -> {

                context.appendDecodeId(method);
                appendRead(method, responseType, "findById", GrpcBodyContext.ID);
            }
            case FIND_BY_BUSINESS_KEY -> {

                context.appendBusinessKey(method);
                appendRead(method, responseType, "findByBusinessKey", GrpcBodyContext.BUSINESS_KEY);
            }
            case FIND_ALL -> appendFindAll(method, responseType);
            case SAVE -> appendSave(method, responseType);
            case UPDATE_BY_ID -> appendUpdateById(method, responseType);
            default -> appendDeleteById(method, responseType);
        }
    }

    private void appendRead(
        final MethodSpec.Builder method, final ClassName responseType, final String lookup, final String argument) {

        method.addStatement("final $T $N = $N.$N($N)", surface.useCaseType(), GrpcBodyContext.RESULT,
            GrpcBodyContext.SERVICE_FIELD, lookup, argument);
        appendEmit(method, responseType, GrpcBodyContext.RESULT);
    }

    /**
     * Emits one message per row rather than a single collection.
     *
     * <p>
     * A server-streaming procedure writes each row as it is read, so
     * neither side has to hold the whole page in memory and the client
     * can begin consuming before the server has finished.
     * </p>
     *
     * @param method       the procedure being built.
     * @param responseType the message each row is emitted as.
     */
    private void appendFindAll(final MethodSpec.Builder method, final ClassName responseType) {

        context.appendPageSizeFallback(method);
        method.beginControlFlow("for (final $T $N: $N.findAll($T.empty(), $T.of($T.ofSize(size), $T.unsorted())))",
            surface.useCaseType(), GrpcBodyContext.RESULT, GrpcBodyContext.SERVICE_FIELD, GrpcClassNames.FILTER_REQUEST,
            GrpcClassNames.FIND_ALL_QUERY, GrpcClassNames.PAGE_REQUEST, GrpcClassNames.ORDER);
        appendEmit(method, responseType, GrpcBodyContext.RESULT);
        method.endControlFlow();
    }

    private void appendSave(final MethodSpec.Builder method, final ClassName responseType) {

        context.appendBuildModel(method, false);
        method.addStatement("final $T $N = $N.save($N)", surface.useCaseType(), GrpcBodyContext.RESULT,
            GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.MODEL);
        appendEmit(method, responseType, GrpcBodyContext.RESULT);
    }

    private void appendUpdateById(final MethodSpec.Builder method, final ClassName responseType) {

        context.appendDecodeId(method);
        context.appendBuildModel(method, true);
        method.addStatement("final $T $N = $N.updateById($N, $N)", surface.useCaseType(), GrpcBodyContext.RESULT,
            GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.ID, GrpcBodyContext.MODEL);
        appendEmit(method, responseType, GrpcBodyContext.RESULT);
    }

    private void appendDeleteById(final MethodSpec.Builder method, final ClassName responseType) {

        context.appendDecodeId(method);
        method.addStatement("$N.deleteById($N)", GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.ID)
            .addStatement("$N.onNext($T.newBuilder().$N(true).build())", GrpcBodyContext.OBSERVER, responseType,
                GrpcNames.setter(GrpcProtoRenderer.DELETED_FIELD, false));
    }

    private void appendEmit(final MethodSpec.Builder method, final ClassName responseType, final String source) {

        method.addStatement("$N.onNext($T.newBuilder().$N($L).build())", GrpcBodyContext.OBSERVER, responseType,
            GrpcNames.setter(GrpcProtoRenderer.PAYLOAD_FIELD, false), context.messageOf(source));
    }

    /**
     * Builds the constructor the host framework injects through.
     *
     * <p>
     * The configured bulk limits are taken only when a batch procedure is
     * published, and the application validator only when a procedure
     * receives a payload: asking for them unconditionally would make every
     * gRPC service depend on beans it never reads.
     * </p>
     *
     * @param  serviceType the use-case service the procedures drive.
     * @param  batches     whether the batch procedure is published.
     * @return             the generated constructor.
     */
    private MethodSpec constructor(final ClassName serviceType, final boolean batches) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(serviceType, GrpcBodyContext.SERVICE_FIELD).addModifiers(Modifier.FINAL).build());

        if (batches) {

            constructor.addParameter(ParameterSpec.builder(GrpcClassNames.BULK_PROPERTIES, BULK_PROPERTIES_FIELD)
                .addModifiers(Modifier.FINAL)
                .build());
        }
        constructor.addStatement(ASSIGN_FIELD, GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.SERVICE_FIELD);

        if (batches) {

            constructor.addStatement(ASSIGN_FIELD, BULK_PROPERTIES_FIELD, BULK_PROPERTIES_FIELD);
        }

        if (GrpcBodyContext.acceptsPayload(surface)) {

            injectField(constructor, ProcessorClassNames.VALIDATOR, GrpcValidationGroups.VALIDATOR_FIELD);
        }
        injectMappers(constructor);
        return constructor.build();
    }

    private void injectMappers(final MethodSpec.Builder constructor) {

        if (!surface.wire().mapped()) {

            return;
        }
        injectField(constructor, GrpcWireAssembler.dtoMapperType(surface), GrpcWireAssembler.DTO_MAPPER_FIELD);

        if (surface.isReactive()) {

            injectField(constructor, GrpcWireAssembler.entityMapperType(surface),
                GrpcWireAssembler.ENTITY_MAPPER_FIELD);
        }
    }

    private static void injectField(final MethodSpec.Builder constructor, final ClassName type, final String name) {

        constructor.addParameter(ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, name, name);
    }
}
