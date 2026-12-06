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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates the reactive controller serving a child's rows under its parent's
 * path — {@code GET /albums/{albumId}/tracks} and its {@code /count}.
 *
 * <p>
 * The foreign key lives on the child's row, so the parent's collection is an
 * ordinary filtered read of the child correlated by that column: no join, which
 * is what makes it expressible on a store that has none. The read goes through
 * the child's own service, so it is answered exactly like {@code GET /tracks}
 * would answer it — the same paged envelope with its total, the same response
 * record, and, for a child that declares row ownership, the same narrowing to
 * the caller's rows.
 * </p>
 *
 * <p>
 * The endpoint is owed either by the child's {@code SUB_RESOURCE} or by a read
 * the parent declared on its inverse collection: both ask for the same rows, and
 * only this side can correlate them.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile controller = new ReactiveSubResourceControllerGenerator(trackMetadata, albumRelationship, "/albums",
 *     "proc.Name", new SubResourceEndpoints(true, true, false)).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    SubResourceCoordinator
 * @since  0.9.0
 */
final class ReactiveSubResourceControllerGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Field assignment pattern. */
    private static final String ASSIGN = "this.$N = $N";

    /** The filter local both endpoints build. */
    private static final String FILTER = "filter";

    /** The page query parameter. */
    private static final String QUERY = "query";

    /** The request body parameter. */
    private static final String BODY = "body";

    /** The generated helper mapping a stored row to the response body. */
    private static final String RESPONSE_MAPPER = "responseMapper";

    /** The service field and constructor parameter. */
    private static final String SERVICE = "service";

    /** The emitted correlating filter, shared by both endpoints. */
    private static final String CORRELATE = "final $T $N = $T.of($T.of($S, $T.EQ, $N))";

    /** The child entity whose rows are served. */
    private final EntityMetadata child;

    /** The child's to-one relationship to the parent. */
    private final RelationshipDescriptor relationship;

    /** The parent's REST path. */
    private final String parentPath;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The child's row-ownership weave. */
    private final ReactiveServiceOwnershipWeave ownership;

    /** The child's wire types. */
    private final ReactiveWireBinding wire;

    /** The endpoints the coordinator settled on. */
    private final SubResourceEndpoints endpoints;

    /**
     * Creates the generator for one child-to-parent relationship.
     *
     * @param childMetadata the child entity.
     * @param toParent      the child's to-one relationship to the parent.
     * @param parentRest    the parent's REST path.
     * @param processor     the canonical processor name.
     * @param owed          the endpoints to generate.
     */
    ReactiveSubResourceControllerGenerator(
        final EntityMetadata childMetadata, final RelationshipDescriptor toParent, final String parentRest,
        final String processor, final SubResourceEndpoints owed) {

        this.endpoints = owed;
        this.child = childMetadata;
        this.relationship = toParent;
        this.parentPath = parentRest;
        this.processorName = processor;
        this.ownership = new ReactiveServiceOwnershipWeave(childMetadata);
        this.wire = ReactiveWireBinding.of(childMetadata);
    }

    /**
     * Generates the controller.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final String parentSimple = relationship.targetSourceType().simpleName();
        final String basePath = parentPath + "/{" + parentId() + '}' + child.restPath();

        final TypeSpec.Builder builder
            = TypeSpec.classBuilder(parentSimple + child.entitySimpleName() + "SubResourceController")
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(SpringClassNames.REST_CONTROLLER)
                .addAnnotation(VersioningEmitter.controllerMapping(basePath, child.apiMeta()))
                .addAnnotation(
                    AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
                .addField(FieldSpec.builder(serviceType(), SERVICE, Modifier.PRIVATE, Modifier.FINAL).build());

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
        builder.addMethod(constructor()).addMethod(wire.privateResponseMapper(RESPONSE_MAPPER));

        if (endpoints.create()) {

            builder.addMethod(wire.privateRequestMapper("requestMapper")).addMethod(create());
        }

        if (endpoints.list()) {

            builder.addMethod(list());
        }

        if (endpoints.count()) {

            builder.addMethod(count());
        }

        return JavaFile.builder(child.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec constructor() {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType(), SERVICE).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, SERVICE, SERVICE);

        if (ownership.applies()) {

            constructor.addParameter(ownership.parameter())
                .addStatement(ASSIGN, ReactiveServiceOwnershipWeave.FIELD_NAME,
                    ReactiveServiceOwnershipWeave.FIELD_NAME)
                .addParameter(ownership.registryParameter())
                .addStatement(ownership.policyAssignment());
        }

        if (wire.mapped()) {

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

        final TypeName entity = child.entityTypeName();
        final TypeName page = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, wire.responseType());

        return MethodSpec.methodBuilder("list")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringWebClassNames.GET_MAPPING)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, page))
            .addParameter(parentIdParameter())
            .addParameter(
                ParameterSpec.builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entity), QUERY)
                    .build())
            .addStatement(correlation())
            .addStatement("return $L.next().map(rows -> rows.map($N()))",
                published(CodeBlock.of("$N.findAllPage(", SERVICE), CodeBlock.of("$N, $N)", FILTER, QUERY)),
                RESPONSE_MAPPER)
            .build();
    }

    // The parent comes from the path and only from the path: the body is the child's own request shape,
    // mapped to the entity, and the reference is set on the mapped entity by id.
    private MethodSpec create() {

        final ClassName parentEntity = relationship.targetEntityType();
        final TypeName created = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, wire.responseType());

        return MethodSpec.methodBuilder("create")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.POST_MAPPING)
                .addMember("consumes", "$T.APPLICATION_JSON_VALUE", SpringWebClassNames.MEDIA_TYPE)
                .build())
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, created))
            .addParameter(parentIdParameter())
            .addParameter(RequestBodyValidation.createRequestBodyParameter(child, wire.requestType(), BODY))
            .addStatement(
                "final $T model = requestMapper().apply($N).toBuilder().$N($T.builder().id($N).build()).build()",
                child.entityTypeName(), BODY, relationship.inverseFieldName(), parentEntity, parentId())
            .addStatement("return $L.next().map($N()).map(saved -> $T.status($T.CREATED).body(saved))",
                published(CodeBlock.of("$N.save(", SERVICE), CodeBlock.of("model)")), RESPONSE_MAPPER,
                SpringClassNames.RESPONSE_ENTITY, SpringWebClassNames.HTTP_STATUS)
            .build();
    }

    private MethodSpec count() {

        return MethodSpec.methodBuilder("count")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringWebClassNames.GET_MAPPING).addMember(VALUE, "$S", "/count").build())
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Long.class)))
            .addParameter(parentIdParameter())
            .addStatement(correlation())
            .addStatement("return $L.next()",
                published(CodeBlock.of("$N.countMatching(", SERVICE), CodeBlock.of("$N)", FILTER)))
            .build();
    }

    // An owned child is read through its caller's scope, resolved from the request's own chain; the
    // service's scope-less form answers nothing for an owned entity rather than everything.
    private CodeBlock published(final CodeBlock call, final CodeBlock arguments) {

        if (ownership.applies()) {

            return CodeBlock.of("around(scope -> $Lscope, $L)", call, arguments);
        }
        return CodeBlock.of("$T.toFlux($L$L)", ReactorClassNames.REACTOR_FLOW, call, arguments);
    }

    private CodeBlock correlation() {

        return CodeBlock.of(CORRELATE, SpringClassNames.FILTER_REQUEST, FILTER, SpringClassNames.FILTER_REQUEST,
            SpringClassNames.FILTER_CRITERION,
            ForeignKeyColumns.of(relationship.inverseFieldName(), relationship.joinColumn()),
            SpringClassNames.FILTER_OPERATOR, parentId());
    }

    private ParameterSpec parentIdParameter() {

        return ParameterSpec.builder(child.boxedIdType(), parentId())
            .addAnnotation(SpringWebClassNames.PATH_VARIABLE)
            .build();
    }

    private String parentId() {

        return relationship.inverseFieldName() + "Id";
    }

    private ClassName serviceType() {

        return ClassName.get(child.packageName(), child.entitySimpleName() + "Service");
    }
}
