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

import java.util.List;
import java.util.concurrent.Flow;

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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * Generates the per-projection reactive stack — repository, service, controller — for one
 * {@code @Queryable(projections = {...})} record on an R2DBC entity.
 *
 * <p>
 * The peer of the blocking {@code ProjectionStackGenerator}. The repository reads through
 * {@code R2dbcProjectionReader}, which selects only the columns the record takes. The owner scope is composed
 * into every read of an owned entity exactly as the entity's own persistence adapter composes it
 * ({@code R2dbcOwnershipResolver}, and the parent reach of an entity owned through another), so the by-id lookup,
 * the page, its total and every cursor page confine themselves to the caller's rows. The soft-delete visibility of a
 * soft-deleted entity is a standing criteria of the reader. The controller resolves the scope from the request
 * ({@code ReactiveOwnedController}) before the call crosses into the {@code Flow} ports.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveProjectionStackGenerator gen = new ReactiveProjectionStackGenerator(metadata, descriptor, "proc.Name", true);
 *
 * List<JavaFile> files = gen.generate();
 * // LockerSummaryRepository, LockerSummaryService, LockerSummaryController
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class ReactiveProjectionStackGenerator {

    /** Suffix of the generated repository. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix of the generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated controller. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Field-getter return template. */
    private static final String RETURN_FIELD = "return $N";

    /** The reactive template parameter and field name. */
    private static final String TEMPLATE = "template";

    /** The reader field name. */
    private static final String READER = "reader";

    /** The path variable and by-id parameter name. */
    private static final String ID = "id";

    /** The query parameter name. */
    private static final String QUERY = "query";

    /** The filter parameter name. */
    private static final String FILTER = "filter";

    /** Template for an empty criteria. */
    private static final String EMPTY_CRITERIA = "$T.empty()";

    /** Template for the controller's delegation to the mixin's default method. */
    private static final String SUPER_DELEGATE = "return $T.super.$N($N)";

    /** The name of the by-id projected read method. */
    private static final String FIND_BY_ID = "findByIdProjected";

    /** The name of the paged projected read method. */
    private static final String FIND_ALL = "findAllProjected";

    /** The source entity metadata. */
    private final EntityMetadata metadata;

    /** The resolved projection descriptor. */
    private final ProjectionDescriptor descriptor;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Whether the entity opts into request-driven filtering. */
    private final boolean filterEnabled;

    /** The ownership emitter shared with the entity's own persistence adapter. */
    private final R2dbcOwnershipEmitter ownership;

    /** The soft-delete emitter, deciding the standing criteria. */
    private final R2dbcSoftDeleteEmitter trash;

    /** The boxed id type. */
    private final TypeName idType;

    /** The generated entity class. */
    private final ClassName entityType;

    /** The projection record class. */
    private final ClassName projectionType;

    ReactiveProjectionStackGenerator(
        final EntityMetadata entityMetadata, final ProjectionDescriptor projectionDescriptor, final String processor,
        final boolean filterable) {

        this.metadata = entityMetadata;
        this.descriptor = projectionDescriptor;
        this.processorName = processor;
        this.filterEnabled = filterable;
        this.ownership = new R2dbcOwnershipEmitter(entityMetadata);
        this.trash = new R2dbcSoftDeleteEmitter(entityMetadata, ownership);
        this.idType = entityMetadata.boxedIdType();
        this.entityType = entityMetadata.entityTypeName();
        this.projectionType = projectionDescriptor.projectionType();
    }

    /**
     * Generates the files in canonical order: repository, service, controller.
     *
     * @return the generated Java files.
     */
    List<JavaFile> generate() {

        return List.of(generateRepository(), generateService(), generateController());
    }

    private JavaFile generateRepository() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(simpleName(REPOSITORY_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(generated())
            .addSuperinterface(parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_ALL));
        }
        builder
            .addField(FieldSpec
                .builder(ParameterizedTypeName.get(ReactiveProjectionClassNames.READER, entityType, projectionType),
                    READER, Modifier.PRIVATE, Modifier.FINAL)
                .build());

        if (ownership.applies()) {

            builder.addField(ownership.field());
        }

        if (ownership.derived()) {

            builder.addField(ownership.reachField());
        }
        builder.addMethod(repositoryConstructor());
        builder.addMethod(repositoryFindById());
        builder.addMethod(repositoryFindAll(false));

        if (filterEnabled) {

            builder.addMethod(repositoryFindAll(true));
        }
        return file(builder);
    }

    private MethodSpec repositoryConstructor() {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE)
                .addModifiers(Modifier.FINAL)
                .build());
        final R2dbcTenantScope tenancy = new R2dbcTenantScope(metadata);
        tenancy.addContextParameter(constructor);

        if (ownership.applies()) {

            constructor.addParameter(ownership.parameter());
            constructor.addStatement(ASSIGN, R2dbcOwnershipEmitter.FIELD_NAME, R2dbcOwnershipEmitter.FIELD_NAME);
        }
        // The projection reads the entity's table, so it reads through the template confined to the request's tenant.
        constructor.addStatement("this.$N = new $T<>($L, $T.class, $T.class, $L)", READER,
            ReactiveProjectionClassNames.READER, tenancy.confined(TEMPLATE), entityType, projectionType, standing());

        if (ownership.derived()) {

            constructor.addStatement(ownership.reachInitializer(TEMPLATE));
        }
        return constructor.build();
    }

    private CodeBlock standing() {

        if (trash.applies()) {

            return trash.visible();
        }
        return CodeBlock.of(EMPTY_CRITERIA, R2dbcClassNames.CRITERIA);
    }

    private MethodSpec repositoryFindById() {

        final CodeBlock lookup;

        if (ownership.applies()) {

            lookup = CodeBlock.of("$N.findOne($L)", READER, ownership.idCriteria());
        } else {

            lookup = CodeBlock.of("$N.findOne($T.where($S).is($N))", READER, R2dbcClassNames.CRITERIA, ID, ID);
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder(FIND_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), projectionType))
            .addParameter(ownership.scopeParameter())
            .addParameter(ParameterSpec.builder(idType, ID).addModifiers(Modifier.FINAL).build());
        return method.addCode(flowOf(lookup, null)).build();
    }

    private MethodSpec repositoryFindAll(final boolean filtered) {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(FIND_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(pagePublisher())
            .addParameter(ownership.scopeParameter());

        if (filtered) {

            method.addParameter(
                ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER).addModifiers(Modifier.FINAL).build());
        }
        method.addParameter(ParameterSpec.builder(findAllQuery, QUERY).addModifiers(Modifier.FINAL).build());
        final CodeBlock criteria = pageCriteria(filtered);
        final CodeBlock page = CodeBlock.of("$N.findPage($L, $N)", READER, criteria, QUERY);

        if (filtered) {

            return method.addCode(flowOf(page, FILTER)).build();
        }
        return method.addCode(flowOf(page, null)).build();
    }

    private CodeBlock pageCriteria(final boolean filtered) {

        if (ownership.applies()) {

            return ownership.criteriaFor(filtered, FILTER);
        }

        if (filtered) {

            return CodeBlock.of("$T.toCriteria($N)", R2dbcClassNames.RELATIONAL_CRITERIA_FACTORY, FILTER);
        }
        return CodeBlock.of(EMPTY_CRITERIA, R2dbcClassNames.CRITERIA);
    }

    // An entity owned through a parent learns its reachable rows from the store first, so the read is composed
    // inside that answer; every other entity reads straight away.
    private CodeBlock flowOf(final CodeBlock publisher, final @Nullable String filterParam) {

        return CodeBlock.builder()
            .addStatement("return $T.toFlow($L)", ReactorClassNames.REACTOR_FLOW,
                ownership.reach(filterParam, publisher, false))
            .build();
    }

    private ParameterizedTypeName pagePublisher() {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class),
            ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, projectionType));
    }

    private JavaFile generateService() {

        final ClassName repositoryType = ClassName.get(metadata.packageName(), simpleName(REPOSITORY_SUFFIX));
        final String repositoryField = fieldName(REPOSITORY_SUFFIX);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(simpleName(SERVICE_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(generated())
            .addSuperinterface(parameterised(ReactiveProjectionClassNames.INPUT_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.INPUT_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.INPUT_FIND_ALL));
        }
        injected(builder, repositoryType, repositoryField);
        builder.addMethod(getter("getReactiveOutputPortFindByIdProjected",
            parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_BY_ID), repositoryField));

        if (filterEnabled) {

            builder.addMethod(getter("getReactiveOutputPortFindAllFilteredProjected",
                parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_ALL_FILTERED), repositoryField));
        } else {

            builder.addMethod(getter("getReactiveOutputPortFindAllProjected",
                parameterised(ReactiveProjectionClassNames.OUTPUT_FIND_ALL), repositoryField));
        }
        return file(builder);
    }

    private JavaFile generateController() {

        final ClassName serviceType = ClassName.get(metadata.packageName(), simpleName(SERVICE_SUFFIX));
        final String serviceField = fieldName(SERVICE_SUFFIX);
        final ReactiveServiceOwnershipWeave scope = new ReactiveServiceOwnershipWeave(metadata);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(simpleName(CONTROLLER_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(ReactiveOpenApi.requestMapping(metadata))
            .addAnnotation(generated());

        if (scope.applies()) {

            builder.addSuperinterface(ReactiveStackClassNames.REACTIVE_OWNED_CONTROLLER)
                .addField(scope.field())
                .addField(scope.policyField());
        }
        builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.CONTROLLER_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.CONTROLLER_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(ReactiveProjectionClassNames.CONTROLLER_FIND_ALL));
        }
        builder.addField(FieldSpec.builder(serviceType, serviceField, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addMethod(controllerConstructor(serviceType, serviceField, scope));

        if (scope.applies()) {

            scope.mixinAccessors().forEach(builder::addMethod);
        }
        builder.addMethod(getter("getReactiveInputPortFindByIdProjected",
            parameterised(ReactiveProjectionClassNames.INPUT_FIND_BY_ID), serviceField));

        if (filterEnabled) {

            builder.addMethod(getter("getReactiveInputPortFindAllFilteredProjected",
                parameterised(ReactiveProjectionClassNames.INPUT_FIND_ALL_FILTERED), serviceField));
        } else {

            builder.addMethod(getter("getReactiveInputPortFindAllProjected",
                parameterised(ReactiveProjectionClassNames.INPUT_FIND_ALL), serviceField));
        }
        builder.addMethod(controllerFindById());
        builder.addMethod(controllerFindAll());
        ReactiveReadCache.addTo(builder, metadata);
        return file(builder);
    }

    private MethodSpec controllerConstructor(
        final ClassName serviceType, final String serviceField, final ReactiveServiceOwnershipWeave scope) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, serviceField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, serviceField, serviceField);

        if (scope.applies()) {

            constructor.addParameter(scope.parameter())
                .addParameter(scope.registryParameter())
                .addStatement(ASSIGN, ReactiveServiceOwnershipWeave.FIELD_NAME,
                    ReactiveServiceOwnershipWeave.FIELD_NAME)
                .addStatement(scope.policyAssignment());
        }
        return constructor.build();
    }

    private MethodSpec controllerFindById() {

        final ClassName mono = ReactorClassNames.MONO;
        final TypeName response = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, projectionType);
        return MethodSpec.methodBuilder(FIND_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(getMapping("/{" + ID + "}/" + descriptor.byIdSegment()))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(mono, response))
            .addParameter(ParameterSpec.builder(idType, ID).addAnnotation(SpringWebClassNames.PATH_VARIABLE).build())
            .addStatement(SUPER_DELEGATE, ReactiveProjectionClassNames.CONTROLLER_FIND_BY_ID, FIND_BY_ID, ID)
            .build();
    }

    private MethodSpec controllerFindAll() {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);
        final TypeName response = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY,
            ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, projectionType));
        final MethodSpec.Builder method = MethodSpec.methodBuilder(FIND_ALL)
            .addAnnotation(getMapping("/" + descriptor.collectionSegment()))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, response));

        if (filterEnabled) {

            final ClassName typedFilter
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "FilterRequest");
            return method.addParameter(ParameterSpec.builder(typedFilter, FILTER).build())
                .addParameter(ParameterSpec.builder(findAllQuery, QUERY).build())
                .addStatement("return $T.super.$N($N.toFilterRequest(), $N)",
                    ReactiveProjectionClassNames.CONTROLLER_FIND_ALL_FILTERED, FIND_ALL, FILTER, QUERY)
                .build();
        }
        return method.addAnnotation(Override.class)
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY).build())
            .addStatement(SUPER_DELEGATE, ReactiveProjectionClassNames.CONTROLLER_FIND_ALL, FIND_ALL, QUERY)
            .build();
    }

    private static void injected(final TypeSpec.Builder builder, final ClassName type, final String field) {

        builder.addField(FieldSpec.builder(type, field, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(type, field).addModifiers(Modifier.FINAL).build())
                .addStatement(ASSIGN, field, field)
                .build());
    }

    private static MethodSpec getter(final String name, final TypeName returnType, final String backingField) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, backingField)
            .build();
    }

    private static AnnotationSpec getMapping(final String path) {

        return AnnotationSpec.builder(SpringWebClassNames.GET_MAPPING).addMember(VALUE, "$S", path).build();
    }

    private ParameterizedTypeName parameterised(final ClassName raw) {

        return ParameterizedTypeName.get(raw, idType, entityType, projectionType);
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private JavaFile file(final TypeSpec.Builder builder) {

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private String simpleName(final String suffix) {

        return projectionType.simpleName() + suffix;
    }

    private String fieldName(final String suffix) {

        return NamingConventions.decapitalize(projectionType.simpleName()) + suffix;
    }
}
