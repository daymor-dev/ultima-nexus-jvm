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
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkReadSideEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates the controller serving the owners of a many-to-many under a
 * target's path — {@code GET /tags/{tagId}/tracks} and its {@code /count} —
 * the read declared on the inverse side of the association.
 *
 * <p>
 * The owning side holds the join table, so it is the only side that can
 * correlate the rows, and the rows are its own: they are read through the
 * owner's own surface, so the answer is shaped, paged and — for an owner that
 * declares row ownership — narrowed exactly like the owner's own list. They also accept
 * the owner's typed filter, paging, sort and {@code total=true} as that list does. How the
 * correlation is expressed depends on the store. JPA walks the association in
 * its criteria, as {@code tags.id = :tagId}. A store that cannot join reads the
 * owner ids from the join table first, through the link service, and then asks
 * for those ids.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile controller = new InverseLinkControllerGenerator(trackMetadata, tagsRelationship, linkService, "proc.Name",
 *     new SubResourceEndpoints(true, true, false)).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ManyToManyCoordinator
 * @since  0.9.0
 */
final class InverseLinkControllerGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Field assignment pattern. */
    private static final String ASSIGN = "this.$N = $N";

    /** The owner-rows field and constructor parameter. */
    private static final String OWNERS = "owners";

    /** The link-service field and constructor parameter. */
    private static final String LINKS = "links";

    /** The helper building the correlating filter. */
    private static final String LINKED_TO = "linkedTo";

    /** The owner-ids parameter of that helper. */
    private static final String IDS = "ids";

    /** The typed-filter parameter of both endpoints. */
    private static final String FILTER = "filter";

    /** The page query parameter of the reactive listing. */
    private static final String QUERY = "query";

    /** The generated helper mapping a stored row to the response body. */
    private static final String RESPONSE_MAPPER = "responseMapper";

    /** The identifier column the owners are fetched by. */
    private static final String ID = "id";

    /** The scope resolver over an owned target's rows. */
    private static final String TARGET_SCOPE_RESOLVER = "targetScopeResolver";

    /** The owned target's ownership policy. */
    private static final String TARGET_POLICY = "targetPolicy";

    /** The owning entity whose rows are served. */
    private final EntityMetadata owner;

    /** The owner's many-to-many to the target. */
    private final RelationshipDescriptor relationship;

    /** The link service reading the join table, or {@code null} when the store joins itself. */
    private final @Nullable ClassName linkService;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The endpoints the coordinator settled on. */
    private final SubResourceEndpoints endpoints;

    /** The owner's row-ownership weave. */
    private final ReactiveServiceOwnershipWeave ownership;

    /** The owner's wire types on the reactive stack. */
    private final ReactiveWireBinding wire;

    /** The owner's own typed filter, bound as {@code GET} on its collection binds it. */
    private final ParameterSpec filterParameter;

    /**
     * Creates the generator for one owning many-to-many.
     *
     * @param ownerMetadata the owning entity.
     * @param toTarget      its many-to-many to the target.
     * @param service       the link service reading the join table, or
     *                      {@code null} when the store walks the association
     *                      itself.
     * @param processor     the canonical processor name.
     * @param owed          the endpoints to generate.
     */
    InverseLinkControllerGenerator(
        final EntityMetadata ownerMetadata, final RelationshipDescriptor toTarget, final @Nullable ClassName service,
        final String processor, final SubResourceEndpoints owed) {

        this.owner = ownerMetadata;
        this.relationship = toTarget;
        this.linkService = service;
        this.processorName = processor;
        this.endpoints = owed;
        this.ownership = new ReactiveServiceOwnershipWeave(ownerMetadata);
        this.wire = ReactiveWireBinding.of(ownerMetadata);
        this.filterParameter = ParameterSpec.builder(DomainTypes.filterRequestOf(ownerMetadata), FILTER, Modifier.FINAL)
            .addAnnotation(SpringWebClassNames.MODEL_ATTRIBUTE)
            .build();
    }

    /**
     * Generates the controller.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final String targetSimple = relationship.targetSourceType().simpleName();
        final String basePath = relationship.targetRestPath() + "/{" + targetId() + '}' + owner.restPath();

        final TypeSpec.Builder builder
            = TypeSpec.classBuilder(targetSimple + owner.entitySimpleName() + "SubResourceController")
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(SpringClassNames.REST_CONTROLLER)
                .addAnnotation(VersioningEmitter.controllerMapping(basePath, owner.apiMeta()))
                .addAnnotation(
                    AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
                .addField(FieldSpec.builder(ownerSurface(), OWNERS, Modifier.PRIVATE, Modifier.FINAL).build());

        if (linkService != null) {

            builder.addField(FieldSpec.builder(linkService, LINKS, Modifier.PRIVATE, Modifier.FINAL).build());
        }

        if (reactive()) {

            addReactivePlumbing(builder);
        }
        builder.addMethod(constructor());

        if (endpoints.list()) {

            builder.addMethod(list());
        }

        if (endpoints.count()) {

            builder.addMethod(count());
        }
        builder.addMethod(linkedTo());

        return JavaFile.builder(owner.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private boolean reactive() {

        return owner.adapterPlan().hasReactiveRestInput();
    }

    // The reactive listing answers through the owner's service; the blocking one through its input
    // adapter, which is what renders the owner's own response on that stack.
    private ClassName ownerSurface() {

        if (reactive()) {

            return ClassName.get(owner.packageName(), owner.entitySimpleName() + "Service");
        }
        return ClassName.get(owner.packageName(), owner.entitySimpleName() + "InputAdapter");
    }

    private void addReactivePlumbing(final TypeSpec.Builder builder) {

        if (targetScoped()) {

            builder
                .addField(
                    FieldSpec
                        .builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, TARGET_SCOPE_RESOLVER,
                            Modifier.PRIVATE, Modifier.FINAL)
                        .build())
                .addField(FieldSpec
                    .builder(ReactiveStackClassNames.OWNERSHIP_POLICY, TARGET_POLICY, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }

        if (ownership.applies()) {

            builder.addSuperinterface(ReactiveStackClassNames.REACTIVE_OWNED_CONTROLLER)
                .addField(ownership.field())
                .addField(ownership.policyField());
            ownership.mixinAccessors().forEach(builder::addMethod);
        }

        if (wire.mapped()) {

            builder
                .addField(FieldSpec
                    .builder(wire.mapperType(), ReactiveWireBinding.MAPPER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build())
                .addField(
                    FieldSpec
                        .builder(wire.entityMapperType(), ReactiveWireBinding.ENTITY_MAPPER_FIELD, Modifier.PRIVATE,
                            Modifier.FINAL)
                        .build());
        }
        builder.addMethod(wire.privateResponseMapper(RESPONSE_MAPPER));
    }

    private MethodSpec constructor() {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(ownerSurface(), OWNERS).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, OWNERS, OWNERS);

        if (linkService != null) {

            constructor.addParameter(ParameterSpec.builder(linkService, LINKS).addModifiers(Modifier.FINAL).build())
                .addStatement(ASSIGN, LINKS, LINKS);
        }

        if (reactive() && ownership.applies()) {

            constructor.addParameter(ownership.parameter())
                .addStatement(ASSIGN, ReactiveServiceOwnershipWeave.FIELD_NAME,
                    ReactiveServiceOwnershipWeave.FIELD_NAME)
                .addParameter(ownership.registryParameter())
                .addStatement(ownership.policyAssignment());
        }

        if (targetScoped()) {

            constructor
                .addParameter(
                    ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, TARGET_SCOPE_RESOLVER)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement(ASSIGN, TARGET_SCOPE_RESOLVER, TARGET_SCOPE_RESOLVER);

            if (!ownership.applies()) {

                constructor.addParameter(ownership.registryParameter());
            }
            constructor.addStatement("this.$N = $N.policyFor($S).orElseThrow()", TARGET_POLICY,
                ReactiveServiceOwnershipWeave.REGISTRY_PARAM, relationship.targetAccess().entityName());
        }

        if (reactive() && wire.mapped()) {

            constructor
                .addParameter(ParameterSpec.builder(wire.mapperType(), ReactiveWireBinding.MAPPER_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(wire.entityMapperType(), ReactiveWireBinding.ENTITY_MAPPER_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement(ASSIGN, ReactiveWireBinding.MAPPER_FIELD, ReactiveWireBinding.MAPPER_FIELD)
                .addStatement(ASSIGN, ReactiveWireBinding.ENTITY_MAPPER_FIELD, ReactiveWireBinding.ENTITY_MAPPER_FIELD);
        }
        return constructor.build();
    }

    private MethodSpec list() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("list")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringWebClassNames.GET_MAPPING)
            .addParameter(targetIdParameter());

        if (reactive()) {

            final TypeName entity = owner.entityTypeName();
            final TypeName page = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, wire.responseType());

            return method.returns(ParameterizedTypeName.get(ReactorClassNames.MONO, page))
                .addParameter(filterParameter)
                .addParameter(
                    ParameterSpec.builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entity), QUERY)
                        .build())
                .addStatement("return $L.flatMap($N -> $L.next()).map(rows -> rows.map($N()))", ownerIds(), IDS,
                    published(CodeBlock.of("$N.findAllPage(", OWNERS),
                        CodeBlock.of("$N.toFilterRequest().and($N($N)), $N)", FILTER, LINKED_TO, IDS, QUERY)),
                    RESPONSE_MAPPER)
                .build();
        }

        return method.returns(responseEntity())
            .addParameter(filterParameter)
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(owner)), QUERY)
                .build())
            .addStatement("return $N.findAllFiltered($N.toFilterRequest().and($N($L)), $N)", OWNERS, FILTER, LINKED_TO,
                blockingKey(), QUERY)
            .build();
    }

    private MethodSpec count() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("count")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringWebClassNames.GET_MAPPING).addMember(VALUE, "$S", "/count").build())
            .addParameter(targetIdParameter())
            .addParameter(filterParameter);

        if (reactive()) {

            return method.returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Long.class)))
                .addStatement("return $L.flatMap($N -> $L.next())", ownerIds(), IDS,
                    published(CodeBlock.of("$N.countMatching(", OWNERS),
                        CodeBlock.of("$N.toFilterRequest().and($N($N)))", FILTER, LINKED_TO, IDS)))
                .build();
        }

        return method.returns(responseEntity())
            .addStatement("return $N.countFiltered($N.toFilterRequest().and($N($L)))", OWNERS, FILTER, LINKED_TO,
                blockingKey())
            .build();
    }

    // What the correlating filter is built from: the target id itself where the store walks the
    // association, the owner ids read from the join table where it cannot.
    private CodeBlock blockingKey() {

        if (linkService == null) {

            return CodeBlock.of("$N", targetId());
        }
        return CodeBlock.of("$N.$N($N)", LINKS, LinkReadSideEmitter.OWNER_IDS_LINKED_TO, targetId());
    }

    // An owned target is read within the caller's scope over it, so a tag another subject owns has no
    // owners to this caller and answers the empty page an unknown one would.
    private CodeBlock ownerIds() {

        if (targetScoped()) {

            return CodeBlock.of("$N.scopeFor($N).flatMap(scope -> $T.toFlux($N.$N(scope, $N)).next())",
                TARGET_SCOPE_RESOLVER, TARGET_POLICY, ReactorClassNames.REACTOR_FLOW, LINKS,
                LinkReadSideEmitter.OWNER_IDS_LINKED_TO, targetId());
        }
        return CodeBlock.of("$T.toFlux($N.$N($N)).next()", ReactorClassNames.REACTOR_FLOW, LINKS,
            LinkReadSideEmitter.OWNER_IDS_LINKED_TO, targetId());
    }

    private boolean targetScoped() {

        return reactive() && linkService != null && relationship.targetAccess().owned();
    }

    // An owned owner is read through its caller's scope, resolved from the request's own chain.
    private CodeBlock published(final CodeBlock call, final CodeBlock arguments) {

        if (ownership.applies()) {

            return CodeBlock.of("around(scope -> $Lscope, $L)", call, arguments);
        }
        return CodeBlock.of("$T.toFlux($L$L)", ReactorClassNames.REACTOR_FLOW, call, arguments);
    }

    private MethodSpec linkedTo() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(LINKED_TO)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(SpringClassNames.FILTER_REQUEST);

        if (linkService == null) {

            return method
                .addParameter(
                    ParameterSpec.builder(owner.boxedIdType(), targetId()).addModifiers(Modifier.FINAL).build())
                .addStatement("return $T.of($T.of($S, $T.EQ, $N))", SpringClassNames.FILTER_REQUEST,
                    SpringClassNames.FILTER_CRITERION, relationship.inverseFieldName() + '.' + ID,
                    SpringClassNames.FILTER_OPERATOR, targetId())
                .build();
        }

        // The contract refuses an IN with no values, and a target linked to nothing is ordinary: no
        // owner has a null identifier, so asking for one answers the empty page in the owner's own shape.
        return method
            .addParameter(
                ParameterSpec.builder(ParameterizedTypeName.get(ClassName.get(List.class), owner.boxedIdType()), IDS)
                    .addModifiers(Modifier.FINAL)
                    .build())
            .beginControlFlow("if ($N.isEmpty())", IDS)
            .addStatement("return $T.of($T.of($S, $T.IS_NULL))", SpringClassNames.FILTER_REQUEST,
                SpringClassNames.FILTER_CRITERION, ID, SpringClassNames.FILTER_OPERATOR)
            .endControlFlow()
            .addStatement("return $T.of($T.in($S, $T.IN, new $T<>($N)))", SpringClassNames.FILTER_REQUEST,
                SpringClassNames.FILTER_CRITERION, ID, SpringClassNames.FILTER_OPERATOR, ClassName.get(ArrayList.class),
                IDS)
            .build();
    }

    private ParameterSpec targetIdParameter() {

        return ParameterSpec.builder(owner.boxedIdType(), targetId())
            .addAnnotation(SpringWebClassNames.PATH_VARIABLE)
            .build();
    }

    private String targetId() {

        return NamingConventions.decapitalize(relationship.targetSourceType().simpleName()) + "Id";
    }

    private static TypeName responseEntity() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }
}
