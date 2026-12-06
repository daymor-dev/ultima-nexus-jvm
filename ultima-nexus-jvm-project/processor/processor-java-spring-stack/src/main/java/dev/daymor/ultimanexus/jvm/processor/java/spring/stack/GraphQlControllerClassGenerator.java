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

import java.util.Objects;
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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportKind;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlAccessRoles;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlQuerySurface;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSchemaRenderer;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}GraphQlController} — the annotated
 * resolver backing the entity's generated schema fragment.
 *
 * <p>
 * The resolver holds no use-case logic. Each mapped method calls the
 * same input port the REST controller calls, so the two transports
 * cannot drift: a rule enforced in the service applies identically
 * whichever one the caller used.
 * </p>
 *
 * <p>
 * A filterable list query binds its {@code filter} argument into the very
 * {@code {Entity}FilterRequest} record the REST controller binds, and the
 * count query folds the same record into the service's filtered count, so
 * a criterion selects the same rows over both transports.
 * </p>
 *
 * <p>
 * A {@code @Secured} entity's queries, mutations and subscription each
 * carry the role guard of their operation, emitted by
 * {@link GraphQlAuthorization}, so the entity's role matrix holds over
 * GraphQL exactly as it does over REST and gRPC.
 * </p>
 *
 * <p>
 * On the reactive stack the service answers publishers, so every query and
 * mutation returns a {@code Mono} of what its blocking peer returns. That is
 * also what lets the role guard hold there: reactive method security
 * evaluates a guard only on a method returning a publisher, when it is
 * subscribed.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlControllerClassGenerator gen = new GraphQlControllerClassGenerator(metadata, queryConfig, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaRenderer
 * @since  0.9.0
 */
public final class GraphQlControllerClassGenerator {

    /** Suffix forming the generated resolver class name. */
    private static final String SUFFIX = "GraphQlController";

    /** Suffix of the generated service the resolver drives. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The service field name. */
    private static final String SERVICE_FIELD = "service";

    /** The connection-assembler field name. */
    private static final String ASSEMBLER_FIELD = "connectionAssembler";

    /** The subscription-bridge provider field name. */
    private static final String BRIDGE_FIELD = "subscriptionBridgeProvider";

    /** The tenant-context provider field name. */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The method composing the checks a mutation runs on the model before writing it. */
    private static final String WRITE_CHECKS_METHOD = "writeChecks";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The identifier argument name, in both the schema and the resolver. */
    private static final String ID = "id";

    /** The filter argument name, in both the schema and the resolver. */
    private static final String FILTER = "filter";

    /** The local variable holding the neutral filter the service receives. */
    private static final String CRITERIA = "criteria";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /** Decides which fields the schema publishes, so resolver and schema agree. */
    private final GraphQlSurface surface;

    /** Decides the filter argument and the count field, as the schema does. */
    private final GraphQlQuerySurface querySurface;

    /** Carries each answer as a value, or as a {@code Mono} on the reactive stack. */
    private final GraphQlResolverAnswers answers;

    /**
     * Creates a resolver generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param queryConfig   the entity's resolved query configuration.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public GraphQlControllerClassGenerator(
        final EntityMetadata metadata, final QueryConfig queryConfig, final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.surface = new GraphQlSurface(metadata);
        this.querySurface = GraphQlQuerySurface.of(surface, queryConfig);
        this.answers = new GraphQlResolverAnswers(metadata.adapterPlan().isReactive());
    }

    /**
     * Generates the resolver as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();

        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(serviceType, SERVICE_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        StackTransportBindings.get().bindEndpoint(type, TransportKind.GRAPHQL);

        addQueries(type, entityType, idType);
        addMutations(type, entityType, idType);
        addSubscription(type);
        addBatchedRelationships(type);
        addWriteChecks(type, entityType);
        type.addMethod(constructor(serviceType));
        return JavaFile.builder(metadata.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void addQueries(final TypeSpec.Builder type, final ClassName entityType, final TypeName idType) {

        if (surface.carries(GraphQlOperation.FIND_BY_ID)) {

            type.addMethod(guarded(
                MethodSpec.methodBuilder(surface.queryFieldName())
                    .addAnnotation(GraphQlStackClassNames.QUERY_MAPPING)
                    .addModifiers(Modifier.PUBLIC)
                    .returns(answers.single(entityType))
                    .addParameter(GraphQlResolverArguments.argument(idType, ID))
                    .addStatement(answers.returning(CodeBlock.of("$N.findById($N)", SERVICE_FIELD, ID))),
                GraphQlOperation.FIND_BY_ID).build());
        }

        if (surface.carries(GraphQlOperation.FIND_BY_BUSINESS_KEY)) {

            type.addMethod(guarded(GraphQlBusinessKeyQuery.resolver(surface, answers, entityType, SERVICE_FIELD),
                GraphQlOperation.FIND_BY_BUSINESS_KEY).build());
        }

        if (surface.carries(GraphQlOperation.FIND_ALL)) {

            type.addField(FieldSpec
                .builder(GraphQlStackClassNames.CONNECTION_ASSEMBLER, ASSEMBLER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
            type.addMethod(listQuery(entityType));
        }

        if (querySurface.counted()) {

            type.addMethod(countQuery());
        }
    }

    private MethodSpec listQuery(final ClassName entityType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(surface.listFieldName())
            .addAnnotation(GraphQlStackClassNames.QUERY_MAPPING)
            .addModifiers(Modifier.PUBLIC)
            .returns(answers.single(ParameterizedTypeName.get(GraphQlStackClassNames.CONNECTION, entityType)))
            .addParameter(GraphQlResolverArguments.nullableArgument(ClassName.get(Integer.class), "first"))
            .addParameter(GraphQlResolverArguments.nullableArgument(ClassName.get(String.class), "after"))
            .addParameter(GraphQlResolverArguments.nullableArgument(ClassName.get(Integer.class), "last"))
            .addParameter(GraphQlResolverArguments.nullableArgument(ClassName.get(String.class), "before"))
            .addStatement("final $T request = new $T(first, after, last, before)",
                GraphQlStackClassNames.CONNECTION_REQUEST, GraphQlStackClassNames.CONNECTION_REQUEST)
            .addStatement("final $T query = $T.of($T.ofSize(request.resolvedSize()), $T.unsorted())",
                ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType), SpringClassNames.FIND_ALL_QUERY,
                GraphQlStackClassNames.PAGE_REQUEST, GraphQlStackClassNames.ORDER);

        @Nullable
        CodeBlock criteria = null;

        if (querySurface.filterable()) {

            bindFilter(method);
            criteria = CodeBlock.of("$N", CRITERIA);
        }
        method.addStatement(answers.listing(CodeBlock.of("$N", SERVICE_FIELD), ASSEMBLER_FIELD, criteria));
        return guarded(method, GraphQlOperation.FIND_ALL).build();
    }

    /**
     * Declares the count query, which counts the rows the same filter would
     * list.
     *
     * <p>
     * Guarded like the list query it mirrors: a count reveals how many rows
     * a filter matches, which is a collection read.
     * </p>
     *
     * @return the count resolver.
     */
    private MethodSpec countQuery() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(querySurface.countFieldName())
            .addAnnotation(GraphQlStackClassNames.QUERY_MAPPING)
            .addModifiers(Modifier.PUBLIC)
            .returns(answers.single(TypeName.LONG));
        bindFilter(method).addStatement(answers.returning(CodeBlock.of("$N.count($N)", SERVICE_FIELD, CRITERIA)));
        return guarded(method, GraphQlOperation.FIND_ALL).build();
    }

    /**
     * Takes the optional {@code filter} argument as the entity's typed filter
     * record and folds it into the neutral filter the service receives.
     *
     * <p>
     * An omitted filter selects every row, as an empty query string does on
     * the REST transport.
     * </p>
     *
     * @param  method the resolver being built.
     * @return        the same builder.
     */
    private MethodSpec.Builder bindFilter(final MethodSpec.Builder method) {

        final ClassName filterType = ClassName.get(metadata.packageName(), querySurface.filterRecordSimpleName());
        return method.addParameter(GraphQlResolverArguments.nullableArgument(filterType, FILTER))
            .addStatement(CodeBlock.of("final $T $N = $N == null ? $T.empty() : $N.toFilterRequest()",
                SpringClassNames.FILTER_REQUEST, CRITERIA, FILTER, SpringClassNames.FILTER_REQUEST, FILTER));
    }

    private void addMutations(final TypeSpec.Builder type, final ClassName entityType, final TypeName idType) {

        final String name = surface.typeName();

        if (surface.carries(GraphQlOperation.SAVE)) {

            final MethodSpec.Builder create = guarded(MethodSpec.methodBuilder("create" + name)
                .addAnnotation(GraphQlStackClassNames.MUTATION_MAPPING)
                .addModifiers(Modifier.PUBLIC)
                .returns(answers.single(entityType))
                .addParameter(GraphQlResolverArguments.inputArgument(surface)), GraphQlOperation.SAVE);
            GraphQlResolverArguments.appendBuild(create, surface, entityType, null);
            type.addMethod(
                create.addStatement("$N().checkCreate($N)", WRITE_CHECKS_METHOD, GraphQlResolverArguments.MODEL)
                    .addStatement(
                        answers.returning(CodeBlock.of("$N.save($N)", SERVICE_FIELD, GraphQlResolverArguments.MODEL)))
                    .build());
        }

        if (surface.carries(GraphQlOperation.UPDATE_BY_ID)) {

            final MethodSpec.Builder update = guarded(MethodSpec.methodBuilder("update" + name)
                .addAnnotation(GraphQlStackClassNames.MUTATION_MAPPING)
                .addModifiers(Modifier.PUBLIC)
                .returns(answers.single(entityType))
                .addParameter(GraphQlResolverArguments.argument(idType, ID))
                .addParameter(GraphQlResolverArguments.inputArgument(surface)), GraphQlOperation.UPDATE_BY_ID);
            GraphQlResolverArguments.appendBuild(update, surface, entityType, ID);
            type.addMethod(
                update.addStatement("$N().checkReplace($N)", WRITE_CHECKS_METHOD, GraphQlResolverArguments.MODEL)
                    .addStatement(answers.returning(
                        CodeBlock.of("$N.updateById($N, $N)", SERVICE_FIELD, ID, GraphQlResolverArguments.MODEL)))
                    .build());
        }

        if (surface.carries(GraphQlOperation.DELETE_BY_ID)) {

            final MethodSpec.Builder delete = MethodSpec.methodBuilder("delete" + name)
                .addAnnotation(GraphQlStackClassNames.MUTATION_MAPPING)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(GraphQlResolverArguments.argument(idType, ID));
            type.addMethod(guarded(answers.delete(delete, CodeBlock.of("$N.deleteById($N)", SERVICE_FIELD, ID)),
                GraphQlOperation.DELETE_BY_ID).build());
        }
    }

    private void addSubscription(final TypeSpec.Builder type) {

        if (!surface.publishesSubscription()) {

            return;
        }
        type.addField(
            FieldSpec
                .builder(providerOf(GraphQlStackClassNames.SUBSCRIPTION_BRIDGE), BRIDGE_FIELD, Modifier.PRIVATE,
                    Modifier.FINAL)
                .build());
        type.addField(
            FieldSpec
                .builder(providerOf(GraphQlStackClassNames.TENANT_CONTEXT), TENANT_PROVIDER_FIELD, Modifier.PRIVATE,
                    Modifier.FINAL)
                .build());
        final MethodSpec.Builder subscription = MethodSpec.methodBuilder(surface.changedFieldName())
            .addAnnotation(GraphQlStackClassNames.SUBSCRIPTION_MAPPING)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactorClassNames.FLUX, GraphQlStackClassNames.CHANGE_EVENT))
            .addStatement("final $T tenant = $N.getIfAvailable()", GraphQlStackClassNames.TENANT_CONTEXT,
                TENANT_PROVIDER_FIELD)
            .addStatement("return $N.getObject().subscribe($S, tenant == null ? null : tenant.getCurrentTenantId())",
                BRIDGE_FIELD, metadata.entitySimpleName());
        GraphQlAuthorization.guard(subscription, security(),
            GraphQlAccessRoles.subscriptionRoles(security().roleMatrix()));
        type.addMethod(subscription.build());
    }

    private MethodSpec.Builder guarded(final MethodSpec.Builder method, final GraphQlOperation operation) {

        GraphQlAuthorization.guard(method, security(), GraphQlAccessRoles.rolesFor(operation, security().roleMatrix()));
        return method;
    }

    private SecurityConfig security() {

        return metadata.dtoContext().securityConfig();
    }

    private void addBatchedRelationships(final TypeSpec.Builder type) {

        for (final ParameterSpec collaborator: GraphQlBatchMappingEmitter.collaborators(surface)) {

            type.addField(
                FieldSpec.builder(collaborator.type, collaborator.name, Modifier.PRIVATE, Modifier.FINAL).build());
        }
        GraphQlBatchMappingEmitter.addBatchMappings(type, surface);
    }

    /**
     * Returns whether a mutation writes a model the checks must run on.
     *
     * @return {@code true} when the surface carries a create or an update.
     */
    private boolean writesModels() {

        return surface.carries(GraphQlOperation.SAVE) || surface.carries(GraphQlOperation.UPDATE_BY_ID);
    }

    /**
     * Declares the checks a mutation runs on the model it writes — the fields a
     * create must carry, then the constraints its REST peer validates — built
     * from the validator provider the controller holds. GraphQL refuses a
     * write-restricted field at compile time, so no acting principal is read.
     * The bound input carries no constraint of its own, so the built model is
     * what is checked — the same model a message or a command-line command
     * writes.
     *
     * @param type       the controller being built.
     * @param entityType the model type the mutations write.
     */
    private void addWriteChecks(final TypeSpec.Builder type, final ClassName entityType) {

        if (!writesModels()) {

            return;
        }
        final ParameterSpec validators = CommandFieldAccessEmission.validatorsParameter();

        // Composed per call rather than in the constructor: building it can throw, and a throwing
        // constructor leaves a half-built bean behind a proxy the container still holds.
        type.addField(FieldSpec.builder(validators.type, validators.name, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.methodBuilder(WRITE_CHECKS_METHOD)
                .addModifiers(Modifier.PRIVATE)
                .returns(ParameterizedTypeName.get(ProcessorClassNames.COMMAND_WRITE_CHECK, entityType))
                .addStatement("return $L",
                    new CommandFieldAccessEmission(metadata, entityType)
                        .writeChecks(CodeBlock.of("$T.of()", Set.class)))
                .build());
    }

    private MethodSpec constructor(final ClassName serviceType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, SERVICE_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, SERVICE_FIELD, SERVICE_FIELD);

        if (writesModels()) {

            final ParameterSpec validators = CommandFieldAccessEmission.validatorsParameter();
            constructor.addParameter(validators).addStatement(ASSIGN_FIELD, validators.name, validators.name);
        }

        if (surface.carries(GraphQlOperation.FIND_ALL)) {

            constructor.addParameter(ParameterSpec.builder(GraphQlStackClassNames.CONNECTION_ASSEMBLER, ASSEMBLER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build()).addStatement(ASSIGN_FIELD, ASSEMBLER_FIELD, ASSEMBLER_FIELD);
        }

        if (surface.publishesSubscription()) {

            constructor
                .addParameter(
                    ParameterSpec.builder(providerOf(GraphQlStackClassNames.SUBSCRIPTION_BRIDGE), BRIDGE_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement(ASSIGN_FIELD, BRIDGE_FIELD, BRIDGE_FIELD)
                .addParameter(
                    ParameterSpec.builder(providerOf(GraphQlStackClassNames.TENANT_CONTEXT), TENANT_PROVIDER_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD);
        }

        for (final ParameterSpec collaborator: GraphQlBatchMappingEmitter.collaborators(surface)) {

            constructor.addParameter(collaborator).addStatement(ASSIGN_FIELD, collaborator.name, collaborator.name);
        }
        return constructor.build();
    }

    private static ParameterizedTypeName providerOf(final ClassName type) {

        return ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, type);
    }
}
