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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionColumn;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates the per-projection hexagonal stack — repository,
 * repository impl, service, input adapter, controller — for one
 * {@code @Queryable(projections = {...})} record.
 *
 * <p>
 * The stack is wired through the framework's projected ports
 * ({@code OutputPortFindByIdProjected},
 * {@code OutputPortFindAllProjected} and, when the source entity
 * declares {@code @Queryable(filterable = true)}, also
 * {@code OutputPortFindAllFilteredProjected}). The repository
 * interface is a Spring Data marker; an auto-discovered
 * {@code Impl} class supplies the implementation by delegating to
 * {@code ProjectionCriteriaSupport}, which:
 * </p>
 * <ul>
 * <li>builds the {@code SELECT new P(...)} via JPA Criteria with
 * one {@code LEFT JOIN} per declared singular relationship —
 * preserving rows whose nullable {@code *ToOne} target is
 * {@code null};</li>
 * <li>composes the entity's filter
 * {@code org.springframework.data.jpa.domain.Specification}
 * (built by {@code FilterSpecificationBuilder} from the inbound
 * {@code FilterRequest}) and any {@code customSpec()} layered by
 * the entity's resolver — full operator and traversal parity with
 * the regular filtered read;</li>
 * <li>handles both pagination modes: offset-mode runs a paginated
 * query plus an optional {@code SELECT count(*)}; cursor-mode
 * layers Spring Data 4's {@code KeysetScrollSpecification} keyset
 * predicate + augmented sort onto the same Criteria query;</li>
 * <li>for an {@code @OwnedBy} entity, joins the entity's read
 * predicate ({@code {Entity}OwnershipSpec.requireReadable()}) to the
 * lookup by id, the page, its total and every cursor page, so a row
 * of another owner answers as an absent one.</li>
 * </ul>
 *
 * <p>
 * Each projection gets its own {@code @RestController} so the
 * entity's primary controller stays untouched and a class is
 * never asked to implement the same parameterised MVC interface
 * twice.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionStackGenerator gen = new ProjectionStackGenerator(metadata, descriptor, "proc.Name", true);
 *
 * List<JavaFile> files = gen.generate();
 * // CompanySummaryRepository, CompanySummaryRepositoryImpl,
 * // CompanySummaryService, CompanySummaryInputAdapter, CompanySummaryController
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.LongVariable"
})
public final class ProjectionStackGenerator {

    /** Suffix for the generated projection repository interface. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix for the generated projection repository implementation class. */
    private static final String REPOSITORY_IMPL_SUFFIX = REPOSITORY_SUFFIX + "Impl";

    /** Suffix for the generated projection service class. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix for the generated projection input-adapter class. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Suffix for the generated projection controller class. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** The generated ownership bean's suffix, which holds the entity's read predicate. */
    private static final String OWNERSHIP_SPEC_SUFFIX = "OwnershipSpec";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Constructor-body assignment template. */
    private static final String ASSIGN_TEMPLATE = "this.$N = $N";

    /** Field-getter return template. */
    private static final String RETURN_FIELD = "return $N";

    /** Path-variable bind name shared by the by-id query and controller method. */
    private static final String ID_BIND = "id";

    /** {@code FindAllQuery} parameter name on the generated find-all methods. */
    private static final String QUERY_PARAM = "query";

    /** {@code FilterRequest} parameter name on the generated filter overload. */
    private static final String FILTER_PARAM = "filter";

    /** {@code super}-delegation return template used by the controller's overrides. */
    private static final String SUPER_DELEGATE = "return $T.super.$N($N)";

    /**
     * {@code super}-delegation template for the typed-filter
     * controller method. The generated method declares the typed
     * {@code {Entity}FilterRequest} parameter (not the
     * vendor-neutral {@code FilterRequest}) so Spring's
     * {@code @ModelAttribute} binding populates the typed record
     * from query parameters; the body converts it to a
     * {@code FilterRequest} via
     * {@code TypedFilterRequest.toFilterRequest()} before calling
     * the {@code MvcControllerFindAllFilteredProjected.super}
     * default.
     */
    private static final String SUPER_DELEGATE_TYPED_FILTER = "return $T.super.$N($N.toFilterRequest(), $N)";

    /** Name of the by-id projected read method. */
    private static final String METHOD_FIND_BY_ID = "findByIdProjected";

    /** Name of the paginated projected read method. */
    private static final String METHOD_FIND_ALL = "findAllProjected";

    /** Name of the static {@code ProjectionPlan} field on the generated impl class. */
    private static final String PLAN_FIELD = "PLAN";

    /** Name of the entity-manager field on the generated impl class. */
    private static final String EM_FIELD = "entityManager";

    /** Framework projection output-port package. */
    private static final String OP_PROJECTION = "dev.daymor.ultimanexus.jvm.application.port.output.projection";

    /** Framework projection input-port package. */
    private static final String IP_PROJECTION = "dev.daymor.ultimanexus.jvm.application.port.input.projection";

    /** Framework projection input-adapter package. */
    private static final String IA_PROJECTION = "dev.daymor.ultimanexus.jvm.adapter.input.projection";

    /** Spring Data projection runtime package. */
    private static final String REPO_PROJECTION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection";

    /** Spring service projection package. */
    private static final String SVC_PROJECTION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.projection";

    /** Spring MVC projection controller package. */
    private static final String MVC_PROJECTION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection";

    /** Spring Data Repository marker package. */
    private static final String SPRING_DATA_REPOSITORY = "org.springframework.data.repository";

    /** Jakarta persistence package (holds {@code EntityManager} and {@code @PersistenceContext}). */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** Output-port getter method name shared by the unfiltered service. */
    private static final String GETTER_OUTPUT_PORT_FIND_ALL = "getOutputPortFindAllProjected";

    /** Input-port getter method name shared by the unfiltered input adapter. */
    private static final String GETTER_INPUT_PORT_FIND_ALL = "getInputPortFindAllProjected";

    /** Input-adapter getter method name shared by the unfiltered controller. */
    private static final String GETTER_INPUT_ADAPTER_FIND_ALL = "getInputAdapterFindAllProjected";

    /** {@code List.of(...)}/{@code Set.of(...)} prefix used by the literal-emitting helpers. */
    private static final String COLLECTION_OF_PREFIX = "$T.of(";

    /** Generated typed-filter-request class-name suffix appended to the entity simple name. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** {@code OutputPortFindByIdProjected}. */
    private static final ClassName OUTPUT_PORT_FIND_BY_ID = ClassName.get(OP_PROJECTION, "OutputPortFindByIdProjected");

    /** {@code OutputPortFindAllProjected}. */
    private static final ClassName OUTPUT_PORT_FIND_ALL = ClassName.get(OP_PROJECTION, "OutputPortFindAllProjected");

    /** {@code OutputPortFindAllFilteredProjected}. */
    private static final ClassName OUTPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(OP_PROJECTION, "OutputPortFindAllFilteredProjected");

    /** {@code InputPortFindByIdProjected}. */
    private static final ClassName INPUT_PORT_FIND_BY_ID = ClassName.get(IP_PROJECTION, "InputPortFindByIdProjected");

    /** {@code InputPortFindAllProjected}. */
    private static final ClassName INPUT_PORT_FIND_ALL = ClassName.get(IP_PROJECTION, "InputPortFindAllProjected");

    /** {@code InputPortFindAllFilteredProjected}. */
    private static final ClassName INPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(IP_PROJECTION, "InputPortFindAllFilteredProjected");

    /** {@code InputAdapterFindByIdProjected}. */
    private static final ClassName INPUT_ADAPTER_FIND_BY_ID
        = ClassName.get(IA_PROJECTION, "InputAdapterFindByIdProjected");

    /** {@code InputAdapterFindAllProjected}. */
    private static final ClassName INPUT_ADAPTER_FIND_ALL
        = ClassName.get(IA_PROJECTION, "InputAdapterFindAllProjected");

    /** {@code InputAdapterFindAllFilteredProjected}. */
    private static final ClassName INPUT_ADAPTER_FIND_ALL_FILTERED
        = ClassName.get(IA_PROJECTION, "InputAdapterFindAllFilteredProjected");

    /** {@code ServiceFindByIdProjected}. */
    private static final ClassName SERVICE_FIND_BY_ID = ClassName.get(SVC_PROJECTION, "ServiceFindByIdProjected");

    /** {@code ServiceFindAllProjected}. */
    private static final ClassName SERVICE_FIND_ALL = ClassName.get(SVC_PROJECTION, "ServiceFindAllProjected");

    /** {@code ServiceFindAllFilteredProjected}. */
    private static final ClassName SERVICE_FIND_ALL_FILTERED
        = ClassName.get(SVC_PROJECTION, "ServiceFindAllFilteredProjected");

    /** {@code MvcControllerFindByIdProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_BY_ID
        = ClassName.get(MVC_PROJECTION, "MvcControllerFindByIdProjected");

    /** {@code MvcControllerFindAllProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_ALL
        = ClassName.get(MVC_PROJECTION, "MvcControllerFindAllProjected");

    /** {@code MvcControllerFindAllFilteredProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_ALL_FILTERED
        = ClassName.get(MVC_PROJECTION, "MvcControllerFindAllFilteredProjected");

    /** {@code ProjectionPlan}. */
    private static final ClassName PROJECTION_PLAN = ClassName.get(REPO_PROJECTION, "ProjectionPlan");

    /** {@code ProjectionCriteriaSupport}. */
    private static final ClassName PROJECTION_CRITERIA_SUPPORT
        = ClassName.get(REPO_PROJECTION, "ProjectionCriteriaSupport");

    /** Spring Data {@code Repository}. */
    private static final ClassName REPOSITORY = ClassName.get(SPRING_DATA_REPOSITORY, REPOSITORY_SUFFIX);

    /** {@code @PersistenceContext}. */
    private static final ClassName PERSISTENCE_CONTEXT = ClassName.get(JAKARTA_PERSISTENCE, "PersistenceContext");

    /** {@code EntityManager}. */
    private static final ClassName ENTITY_MANAGER = ClassName.get(JAKARTA_PERSISTENCE, "EntityManager");

    /** {@code List}. */
    private static final ClassName LIST = ClassName.get(List.class);

    /** {@code Set}. */
    private static final ClassName SET = ClassName.get("java.util", "Set");

    /** {@code @GetMapping}. */
    private static final ClassName GET_MAPPING = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "GetMapping");

    /** {@code @PathVariable}. */
    private static final ClassName PATH_VARIABLE
        = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "PathVariable");

    /** The source entity metadata. */
    private final EntityMetadata metadata;

    /** The resolved projection descriptor. */
    private final ProjectionDescriptor descriptor;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Whether the source entity opts into request-driven filtering. */
    private final boolean filterEnabled;

    /** The boxed id type, reused across every generated signature. */
    private final TypeName idType;

    /** The generated entity class name, reused across every generated signature. */
    private final ClassName entityType;

    /** The projection record class name, reused across every generated signature. */
    private final ClassName projectionType;

    /** The typed filter-request class name when {@code filterEnabled}, otherwise {@code null}. */
    private final ClassName typedFilterRequestType;

    /**
     * Creates a new projection stack generator.
     *
     * {@snippet :
     *
     * var gen = new ProjectionStackGenerator(metadata, descriptor, "proc.Name", true);
     * }
     *
     * @param metadata      the source entity metadata
     * @param descriptor    the resolved projection descriptor
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param filterEnabled whether the source entity declares
     *                      {@code @Queryable(filterable = true)}; when
     *                      {@code true}, the generated repository
     *                      and controller wire the filter chain
     *                      ({@code OutputPortFindAllFilteredProjected}
     *                      + {@code MvcControllerFindAllFilteredProjected}
     *                      + a {@code @GetMapping} method binding the
     *                      typed filter request) so the projection
     *                      endpoint accepts the same
     *                      {@code ?<field>_<operator>=<value>}
     *                      query parameters as the entity's regular
     *                      filtered read
     */
    public ProjectionStackGenerator(
        final EntityMetadata metadata, final ProjectionDescriptor descriptor, final String processorName,
        final boolean filterEnabled) {

        this.metadata = metadata;
        this.descriptor = descriptor;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.idType = metadata.boxedIdType();
        this.entityType = metadata.entityTypeName();
        this.projectionType = descriptor.projectionType();

        if (filterEnabled) {

            this.typedFilterRequestType
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
        } else {

            this.typedFilterRequestType = null;
        }
    }

    /**
     * Generates the projection-stack files in canonical order:
     * repository, repository impl, service, input adapter,
     * controller.
     *
     * {@snippet :
     *
     * for (JavaFile file: gen.generate()) {
     *
     *     file.writeTo(filer);
     * }
     * }
     *
     * @return the generated Java files
     */
    public List<JavaFile> generate() {

        return List.of(generateRepository(), generateRepositoryImpl(), generateService(), generateInputAdapter(),
            generateController());
    }

    private JavaFile generateRepository() {

        final TypeSpec.Builder builder = TypeSpec.interfaceBuilder(simpleName(REPOSITORY_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(generated())
            .addSuperinterface(ParameterizedTypeName.get(REPOSITORY, entityType, idType))
            .addSuperinterface(parameterised(OUTPUT_PORT_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(OUTPUT_PORT_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(OUTPUT_PORT_FIND_ALL));
        }
        return file(builder);
    }

    private JavaFile generateRepositoryImpl() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(simpleName(REPOSITORY_IMPL_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(generated())
            .addSuperinterface(parameterised(OUTPUT_PORT_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(OUTPUT_PORT_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(OUTPUT_PORT_FIND_ALL));
        }
        builder.addField(planField());
        builder.addField(FieldSpec.builder(ENTITY_MANAGER, EM_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addAnnotation(PERSISTENCE_CONTEXT)
            .build());
        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(ENTITY_MANAGER, EM_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_TEMPLATE, EM_FIELD, EM_FIELD)
            .build());
        builder.addMethod(generateImplFindById());
        builder.addMethod(generateImplFindAll());

        if (filterEnabled) {

            builder.addMethod(generateImplFindAllFiltered());
        }
        return file(builder);
    }

    private FieldSpec planField() {

        final ParameterizedTypeName planType
            = ParameterizedTypeName.get(PROJECTION_PLAN, idType, entityType, projectionType);
        return FieldSpec.builder(planType, PLAN_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("new $T<>($T.class, $T.class, $L, $L)", PROJECTION_PLAN, entityType, projectionType,
                selectExpressionsLiteral(), joinRelationshipsLiteral())
            .build();
    }

    private CodeBlock selectExpressionsLiteral() {

        final CodeBlock.Builder body = CodeBlock.builder();
        body.add(COLLECTION_OF_PREFIX, LIST);
        boolean first = true;

        for (final ProjectionColumn column: descriptor.columns()) {

            if (!first) {

                body.add(", ");
            }
            body.add("$S", column.selectExpression());
            first = false;
        }
        body.add(")");
        return body.build();
    }

    private CodeBlock joinRelationshipsLiteral() {

        final CodeBlock.Builder body = CodeBlock.builder();
        body.add(COLLECTION_OF_PREFIX, SET);
        boolean first = true;

        for (final String relationship: descriptor.joinRelationships()) {

            if (!first) {

                body.add(", ");
            }
            body.add("$S", relationship);
            first = false;
        }
        body.add(")");
        return body.build();
    }

    // A projection queries the entity directly, past the service and the persistence adapter that narrow every other
    // read of an owned entity, so the repository joins the entity's own read predicate to each of its queries.
    private CodeBlock rowScope() {

        if (!metadata.owned()) {

            return CodeBlock.of("null");
        }
        return CodeBlock.of("$T.requireReadable()",
            ClassName.get(metadata.packageName(), metadata.entitySimpleName() + OWNERSHIP_SPEC_SUFFIX));
    }

    private MethodSpec generateImplFindById() {

        final ParameterizedTypeName optional = ParameterizedTypeName.get(SpringClassNames.OPTIONAL, projectionType);
        return MethodSpec.methodBuilder(METHOD_FIND_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(optional)
            .addParameter(ParameterSpec.builder(idType, ID_BIND).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.findById($N, $N, $N, $L)", PROJECTION_CRITERIA_SUPPORT, EM_FIELD, PLAN_FIELD,
                ID_BIND, rowScope())
            .build();
    }

    private MethodSpec generateImplFindAll() {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);
        final ParameterizedTypeName frameworkPage
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, projectionType);
        return MethodSpec.methodBuilder(METHOD_FIND_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(frameworkPage)
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.findAll($N, $N, null, $L, $N)", PROJECTION_CRITERIA_SUPPORT, EM_FIELD, PLAN_FIELD,
                rowScope(), QUERY_PARAM)
            .build();
    }

    private MethodSpec generateImplFindAllFiltered() {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);
        final ParameterizedTypeName frameworkPage
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, projectionType);
        final ParameterizedTypeName specType = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, entityType);
        final ClassName filterSpecBuilder = ClassName
            .get("dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter", "FilterSpecificationBuilder");
        final ClassName inverseRegistry
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "InverseRegistry");
        return MethodSpec.methodBuilder(METHOD_FIND_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(frameworkPage)
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T spec = new $T<$T>($T.INSTANCE).build($N, null, $N.order())", specType,
                filterSpecBuilder, entityType, inverseRegistry, FILTER_PARAM, QUERY_PARAM)
            .addStatement("return $T.findAll($N, $N, spec, $L, $N)", PROJECTION_CRITERIA_SUPPORT, EM_FIELD, PLAN_FIELD,
                rowScope(), QUERY_PARAM)
            .build();
    }

    private JavaFile generateService() {

        final ClassName repositoryType = ClassName.get(metadata.packageName(), simpleName(REPOSITORY_SUFFIX));
        final String repositoryField = fieldName(REPOSITORY_SUFFIX);
        final ClassName serviceFindAllSuperinterface;

        if (filterEnabled) {

            serviceFindAllSuperinterface = SERVICE_FIND_ALL_FILTERED;
        } else {

            serviceFindAllSuperinterface = SERVICE_FIND_ALL;
        }
        final TypeSpec.Builder builder = openClass(simpleName(SERVICE_SUFFIX), SpringClassNames.SERVICE)
            .addSuperinterface(parameterised(SERVICE_FIND_BY_ID))
            .addSuperinterface(parameterised(serviceFindAllSuperinterface));
        injected(builder, repositoryType, repositoryField);
        builder.addMethod(
            getter("getOutputPortFindByIdProjected", parameterised(OUTPUT_PORT_FIND_BY_ID), repositoryField));
        builder.addMethod(getter(GETTER_OUTPUT_PORT_FIND_ALL, parameterised(OUTPUT_PORT_FIND_ALL), repositoryField));

        if (filterEnabled) {

            builder.addMethod(getter("getOutputPortFindAllFilteredProjected",
                parameterised(OUTPUT_PORT_FIND_ALL_FILTERED), repositoryField));
        }
        builder.addMethod(MethodSpec.methodBuilder("getModelClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), entityType))
            .addStatement("return $T.class", entityType)
            .build());
        return file(builder);
    }

    private JavaFile generateInputAdapter() {

        final ClassName serviceType = ClassName.get(metadata.packageName(), simpleName(SERVICE_SUFFIX));
        final String serviceField = fieldName(SERVICE_SUFFIX);
        final TypeSpec.Builder builder = openClass(simpleName(INPUT_ADAPTER_SUFFIX), SpringClassNames.COMPONENT)
            .addSuperinterface(parameterisedAdapterFindById(INPUT_ADAPTER_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterisedAdapterFindAll(INPUT_ADAPTER_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterisedAdapterFindAll(INPUT_ADAPTER_FIND_ALL));
        }
        injected(builder, serviceType, serviceField);
        builder.addMethod(getter("getInputPortFindByIdProjected", parameterised(INPUT_PORT_FIND_BY_ID), serviceField));

        if (filterEnabled) {

            builder.addMethod(getter(GETTER_INPUT_PORT_FIND_ALL, parameterised(INPUT_PORT_FIND_ALL), serviceField));
            builder.addMethod(getter("getInputPortFindAllFilteredProjected",
                parameterised(INPUT_PORT_FIND_ALL_FILTERED), serviceField));
        } else {

            builder.addMethod(getter(GETTER_INPUT_PORT_FIND_ALL, parameterised(INPUT_PORT_FIND_ALL), serviceField));
        }
        builder.addMethod(adaptableIdentity("findByIdProjectedInputAdapters", idType, idType));
        builder.addMethod(adaptableResponseEntityOk("findByIdProjectedOutputAdapters", projectionType));
        final ParameterizedTypeName pageOfProjection
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, projectionType);
        builder.addMethod(adaptableResponseEntityOk("findAllProjectedOutputAdapters", pageOfProjection));
        return file(builder);
    }

    private MethodSpec adaptableIdentity(final String methodName, final TypeName source, final TypeName target) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, source, target, responseEntityWildcard()))
            .addStatement("return $T.identity()", SpringClassNames.ADAPTABLE)
            .build();
    }

    private MethodSpec adaptableResponseEntityOk(final String methodName, final TypeName source) {

        final ParameterizedTypeName responseWc = responseEntityWildcard();
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, source, responseWc, responseWc))
            .addStatement("return $T.ok()", SpringClassNames.RESPONSE_ENTITY_ADAPTER)
            .build();
    }

    private static ParameterizedTypeName responseEntityWildcard() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    private JavaFile generateController() {

        final ClassName inputAdapterType = ClassName.get(metadata.packageName(), simpleName(INPUT_ADAPTER_SUFFIX));
        final String inputAdapterField = fieldName(INPUT_ADAPTER_SUFFIX);
        final ParameterizedTypeName responseWildcard
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(simpleName(CONTROLLER_SUFFIX))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(metadata.restPath(), metadata.apiMeta()))
            .addAnnotation(generated())
            .addSuperinterface(parameterisedMvcFindById(MVC_CONTROLLER_FIND_BY_ID));

        if (filterEnabled) {

            builder.addSuperinterface(parameterised(MVC_CONTROLLER_FIND_ALL_FILTERED));
        } else {

            builder.addSuperinterface(parameterised(MVC_CONTROLLER_FIND_ALL));
        }
        injected(builder, inputAdapterType, inputAdapterField);
        builder.addMethod(getter("getInputAdapterFindByIdProjected",
            parameterisedAdapterFindById(INPUT_ADAPTER_FIND_BY_ID), inputAdapterField));

        if (filterEnabled) {

            builder.addMethod(getter(GETTER_INPUT_ADAPTER_FIND_ALL, parameterisedAdapterFindAll(INPUT_ADAPTER_FIND_ALL),
                inputAdapterField));
            builder.addMethod(getter("getInputAdapterFindAllFilteredProjected",
                parameterisedAdapterFindAll(INPUT_ADAPTER_FIND_ALL_FILTERED), inputAdapterField));
        } else {

            builder.addMethod(getter(GETTER_INPUT_ADAPTER_FIND_ALL, parameterisedAdapterFindAll(INPUT_ADAPTER_FIND_ALL),
                inputAdapterField));
        }
        builder.addMethod(MethodSpec.methodBuilder(METHOD_FIND_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(getMapping("/{" + ID_BIND + "}/" + descriptor.byIdSegment()))
            .addModifiers(Modifier.PUBLIC)
            .returns(responseWildcard)
            .addParameter(ParameterSpec.builder(idType, ID_BIND).addAnnotation(PATH_VARIABLE).build())
            .addStatement(SUPER_DELEGATE, MVC_CONTROLLER_FIND_BY_ID, METHOD_FIND_BY_ID, ID_BIND)
            .build());

        if (filterEnabled) {

            builder.addMethod(MethodSpec.methodBuilder(METHOD_FIND_ALL)
                .addAnnotation(getMapping("/" + descriptor.collectionSegment()))
                .addModifiers(Modifier.PUBLIC)
                .returns(responseWildcard)
                .addParameter(ParameterSpec.builder(typedFilterRequestType, FILTER_PARAM).build())
                .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).build())
                .addStatement(SUPER_DELEGATE_TYPED_FILTER, MVC_CONTROLLER_FIND_ALL_FILTERED, METHOD_FIND_ALL,
                    FILTER_PARAM, QUERY_PARAM)
                .build());
        } else {

            builder.addMethod(MethodSpec.methodBuilder(METHOD_FIND_ALL)
                .addAnnotation(Override.class)
                .addAnnotation(getMapping("/" + descriptor.collectionSegment()))
                .addModifiers(Modifier.PUBLIC)
                .returns(responseWildcard)
                .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).build())
                .addStatement(SUPER_DELEGATE, MVC_CONTROLLER_FIND_ALL, METHOD_FIND_ALL, QUERY_PARAM)
                .build());
        }
        return file(builder);
    }

    private TypeSpec.Builder openClass(final String name, final ClassName stereotype) {

        return TypeSpec.classBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(stereotype)
            .addAnnotation(generated());
    }

    private static void injected(final TypeSpec.Builder builder, final ClassName type, final String field) {

        builder.addField(FieldSpec.builder(type, field, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(type, field).addModifiers(Modifier.FINAL).build())
                .addStatement(ASSIGN_TEMPLATE, field, field)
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

        return AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", path).build();
    }

    private ParameterizedTypeName parameterised(final ClassName raw) {

        return ParameterizedTypeName.get(raw, idType, entityType, projectionType);
    }

    private ParameterizedTypeName parameterisedAdapterFindById(final ClassName raw) {

        return ParameterizedTypeName.get(raw, idType, idType, entityType, projectionType, responseEntityWildcard());
    }

    private ParameterizedTypeName parameterisedAdapterFindAll(final ClassName raw) {

        return ParameterizedTypeName.get(raw, idType, entityType, projectionType, responseEntityWildcard());
    }

    private ParameterizedTypeName parameterisedMvcFindById(final ClassName raw) {

        return ParameterizedTypeName.get(raw, idType, idType, entityType, projectionType);
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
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
