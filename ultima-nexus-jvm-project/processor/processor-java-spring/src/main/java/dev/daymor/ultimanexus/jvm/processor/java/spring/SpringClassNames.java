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

import com.squareup.javapoet.ClassName;

/**
 * String-based {@link ClassName} constants for Spring and Ultima Nexus framework types used by code generators.
 * Avoids adding compile-time dependencies on Spring or framework libraries by using lookups, so generators can
 * reference these constants without the referenced classes on the processor classpath.
 *
 * {@snippet :
 *
 * TypeSpec.Builder builder = TypeSpec.classBuilder("CompanyRepository").addAnnotation(SpringClassNames.REPOSITORY);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class SpringClassNames {

    /** {@code @Repository}. */
    public static final ClassName REPOSITORY = ClassName.get(Packages.SPRING_STEREOTYPE, "Repository");

    /** {@code @Component}. */
    public static final ClassName COMPONENT = ClassName.get(Packages.SPRING_STEREOTYPE, "Component");

    /** {@code @Configuration}. */
    public static final ClassName CONFIGURATION = ClassName.get(Packages.SPRING_CONTEXT_ANNOTATION, "Configuration");

    /** {@code @Bean}. */
    public static final ClassName BEAN = ClassName.get(Packages.SPRING_CONTEXT_ANNOTATION, "Bean");

    /** {@code @Service}. */
    public static final ClassName SERVICE = ClassName.get(Packages.SPRING_STEREOTYPE, "Service");

    /** {@code @RestController}. */
    public static final ClassName REST_CONTROLLER = ClassName.get(Packages.SPRING_WEB_BIND, "RestController");

    /** {@code @RequestMapping} / {@code @PostMapping} / {@code @PutMapping} / {@code @PatchMapping}. */
    public static final ClassName REQUEST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "RequestMapping");

    /** {@code @PostMapping}. */
    public static final ClassName POST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PostMapping");

    /** {@code @PutMapping}. */
    public static final ClassName PUT_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PutMapping");

    /** {@code @PatchMapping}. */
    public static final ClassName PATCH_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PatchMapping");

    /** {@code @DeleteMapping}. */
    public static final ClassName DELETE_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "DeleteMapping");

    /** {@code ResponseEntity}. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(Packages.SPRING_HTTP, "ResponseEntity");

    /** {@code MvcUriComponentsBuilder}. */
    public static final ClassName MVC_URI_COMPONENTS_BUILDER
        = ClassName.get("org.springframework.web.servlet.mvc.method.annotation", "MvcUriComponentsBuilder");

    /** {@code RepositorySave}. */
    public static final ClassName REPOSITORY_SAVE = ClassName.get(Packages.REPO_WR, "RepositorySave");

    /** {@code RepositoryFindById}. */
    public static final ClassName REPOSITORY_FIND_BY_ID = ClassName.get(Packages.REPO_RD, "RepositoryFindById");

    /** {@code RepositoryExistsById}. */
    public static final ClassName REPOSITORY_EXISTS_BY_ID = ClassName.get(Packages.REPO_RD, "RepositoryExistsById");

    /** {@code RepositoryDeleteById}. */
    public static final ClassName REPOSITORY_DELETE_BY_ID = ClassName.get(Packages.REPO_WR, "RepositoryDeleteById");

    /** {@code RepositoryRestoreById}. */
    public static final ClassName REPOSITORY_RESTORE_BY_ID = ClassName.get(Packages.REPO_WR, "RepositoryRestoreById");

    /** {@code RepositoryFindAll}. */
    public static final ClassName REPOSITORY_FIND_ALL = ClassName.get(Packages.REPO_PAGINATION, "RepositoryFindAll");

    /** {@code RepositoryFindAllFiltered}. */
    public static final ClassName REPOSITORY_FIND_ALL_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryFindAllFiltered");

    /** {@code RepositoryCountFiltered}. */
    public static final ClassName REPOSITORY_COUNT_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryCountFiltered");

    /** {@code RepositoryAggregateFiltered}. */
    public static final ClassName REPOSITORY_AGGREGATE_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryAggregateFiltered");

    /** {@code OutputPortSave}. */
    public static final ClassName OUTPUT_PORT_SAVE = ClassName.get(Packages.OP_WR, "OutputPortSave");

    /** {@code OutputPortFindById}. */
    public static final ClassName OUTPUT_PORT_FIND_BY_ID = ClassName.get(Packages.OP_RD, "OutputPortFindById");

    /** {@code OutputPortLoadVersionSnapshot}. */
    public static final ClassName OUTPUT_PORT_LOAD_VERSION_SNAPSHOT
        = ClassName.get(Packages.OP_RD, "OutputPortLoadVersionSnapshot");

    /** {@code VersionSnapshot}. */
    public static final ClassName VERSION_SNAPSHOT = ClassName.get(Packages.CONTRACT_READABLE, "VersionSnapshot");

    /** {@code VersionedResult}. */
    public static final ClassName VERSIONED_RESULT = ClassName.get(Packages.CONTRACT_READABLE, "VersionedResult");

    /** {@code OutputPortExistsById}. */
    public static final ClassName OUTPUT_PORT_EXISTS_BY_ID = ClassName.get(Packages.OP_RD, "OutputPortExistsById");

    /** {@code OutputPortUpdateById}. */
    public static final ClassName OUTPUT_PORT_UPDATE_BY_ID = ClassName.get(Packages.OP_WR, "OutputPortUpdateById");

    /** The blocking output port answering whether the parent an owned child names is writable. */
    public static final ClassName OUTPUT_PORT_WRITABLE_PARENT
        = ClassName.get(Packages.OP_WR, "OutputPortWritableParent");

    /** {@code OutputPortDeleteById}. */
    public static final ClassName OUTPUT_PORT_DELETE_BY_ID = ClassName.get(Packages.OP_WR, "OutputPortDeleteById");

    /** {@code OutputPortRestoreById}. */
    public static final ClassName OUTPUT_PORT_RESTORE_BY_ID = ClassName.get(Packages.OP_WR, "OutputPortRestoreById");

    /** {@code OutputPortFindAll}. */
    public static final ClassName OUTPUT_PORT_FIND_ALL = ClassName.get(Packages.OP_PAGINATION, "OutputPortFindAll");

    /** {@code OutputPortFindAllFiltered}. */
    public static final ClassName OUTPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortFindAllFiltered");

    /** {@code OutputPortCountFiltered}. */
    public static final ClassName OUTPUT_PORT_COUNT_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortCountFiltered");

    /** {@code OutputPortAggregateFiltered}. */
    public static final ClassName OUTPUT_PORT_AGGREGATE_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortAggregateFiltered");

    /** {@code ServiceSave}. */
    public static final ClassName SERVICE_SAVE = ClassName.get(Packages.SVC_WR, "ServiceSave");

    /** The create service of an owned entity, which decides the owner rather than accepting one. */
    public static final ClassName SERVICE_SAVE_OWNED = ClassName.get(Packages.SVC_WR, "ServiceSaveOwned");

    /** {@code ServiceFindById}. */
    public static final ClassName SERVICE_FIND_BY_ID = ClassName.get(Packages.SVC_RD, "ServiceFindById");

    /** {@code ServiceExistsById}. */
    public static final ClassName SERVICE_EXISTS_BY_ID = ClassName.get(Packages.SVC_RD, "ServiceExistsById");

    /** {@code ServiceUpdateById}. */
    public static final ClassName SERVICE_UPDATE_BY_ID = ClassName.get(Packages.SVC_WR, "ServiceUpdateById");

    /** {@code ServiceUpdateByIdIf} — the compare-and-set replacement service. */
    public static final ClassName SERVICE_UPDATE_BY_ID_IF = ClassName.get(Packages.SVC_WR, "ServiceUpdateByIdIf");

    /** {@code ServicePatchById}. */
    public static final ClassName SERVICE_PATCH_BY_ID = ClassName.get(Packages.SVC_WR, "ServicePatchById");

    /** {@code ServiceDeleteById}. */
    public static final ClassName SERVICE_DELETE_BY_ID = ClassName.get(Packages.SVC_WR, "ServiceDeleteById");

    /** {@code ServiceRestoreById}. */
    public static final ClassName SERVICE_RESTORE_BY_ID = ClassName.get(Packages.SVC_WR, "ServiceRestoreById");

    /** {@code ServiceFindAll}. */
    public static final ClassName SERVICE_FIND_ALL = ClassName.get(Packages.SVC_PAGINATION, "ServiceFindAll");

    /** {@code ServiceFindAllFiltered}. */
    public static final ClassName SERVICE_FIND_ALL_FILTERED
        = ClassName.get(Packages.SVC_FILTER, "ServiceFindAllFiltered");

    /** {@code ServiceCountFiltered}. */
    public static final ClassName SERVICE_COUNT_FILTERED = ClassName.get(Packages.SVC_FILTER, "ServiceCountFiltered");

    /** {@code ServiceAggregateFiltered}. */
    public static final ClassName SERVICE_AGGREGATE_FILTERED
        = ClassName.get(Packages.SVC_FILTER, "ServiceAggregateFiltered");

    /** {@code InputAdapterSave}. */
    public static final ClassName INPUT_ADAPTER_SAVE = ClassName.get(Packages.IA_WR, "InputAdapterSave");

    /** {@code InputAdapterFindById}. */
    public static final ClassName INPUT_ADAPTER_FIND_BY_ID = ClassName.get(Packages.IA_RD, "InputAdapterFindById");

    /** {@code InputAdapterExistsById}. */
    public static final ClassName INPUT_ADAPTER_EXISTS_BY_ID = ClassName.get(Packages.IA_RD, "InputAdapterExistsById");

    /** {@code InputAdapterUpdateById}. */
    public static final ClassName INPUT_ADAPTER_UPDATE_BY_ID = ClassName.get(Packages.IA_WR, "InputAdapterUpdateById");

    /** {@code InputAdapterPatchById} — the PATCH SPI. */
    public static final ClassName INPUT_ADAPTER_PATCH_BY_ID = ClassName.get(Packages.IA_WR, "InputAdapterPatchById");

    /** {@code InputAdapterDeleteById}. */
    public static final ClassName INPUT_ADAPTER_DELETE_BY_ID = ClassName.get(Packages.IA_WR, "InputAdapterDeleteById");

    /** {@code InputAdapterRestoreById}. */
    public static final ClassName INPUT_ADAPTER_RESTORE_BY_ID
        = ClassName.get(Packages.IA_WR, "InputAdapterRestoreById");

    /** {@code InputAdapterFindAll}. */
    public static final ClassName INPUT_ADAPTER_FIND_ALL = ClassName.get(Packages.IA_PAGINATION, "InputAdapterFindAll");

    /** {@code InputAdapterFindAllFiltered}. */
    public static final ClassName INPUT_ADAPTER_FIND_ALL_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterFindAllFiltered");

    /** {@code InputAdapterCountFiltered}. */
    public static final ClassName INPUT_ADAPTER_COUNT_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterCountFiltered");

    /** {@code InputAdapterAggregateFiltered}. */
    public static final ClassName INPUT_ADAPTER_AGGREGATE_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterAggregateFiltered");

    /** {@code InputPortSave}. */
    public static final ClassName INPUT_PORT_SAVE = ClassName.get(Packages.IP_WR, "InputPortSave");

    /** {@code InputPortFindById}. */
    public static final ClassName INPUT_PORT_FIND_BY_ID = ClassName.get(Packages.IP_RD, "InputPortFindById");

    /** {@code InputPortExistsById}. */
    public static final ClassName INPUT_PORT_EXISTS_BY_ID = ClassName.get(Packages.IP_RD, "InputPortExistsById");

    /** {@code InputPortUpdateById}. */
    public static final ClassName INPUT_PORT_UPDATE_BY_ID = ClassName.get(Packages.IP_WR, "InputPortUpdateById");

    /** {@code InputPortApplyPatchById}. */
    public static final ClassName INPUT_PORT_APPLY_PATCH_BY_ID
        = ClassName.get(Packages.IP_WR, "InputPortApplyPatchById");

    /** {@code InputPortDeleteById}. */
    public static final ClassName INPUT_PORT_DELETE_BY_ID = ClassName.get(Packages.IP_WR, "InputPortDeleteById");

    /** {@code InputPortRestoreById}. */
    public static final ClassName INPUT_PORT_RESTORE_BY_ID = ClassName.get(Packages.IP_WR, "InputPortRestoreById");

    /** {@code InputPortFindAll}. */
    public static final ClassName INPUT_PORT_FIND_ALL = ClassName.get(Packages.IP_PAGINATION, "InputPortFindAll");

    /** {@code InputPortFindAllFiltered}. */
    public static final ClassName INPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortFindAllFiltered");

    /** {@code InputPortCountFiltered}. */
    public static final ClassName INPUT_PORT_COUNT_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortCountFiltered");

    /** {@code InputPortAggregateFiltered}. */
    public static final ClassName INPUT_PORT_AGGREGATE_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortAggregateFiltered");

    /** {@code MvcControllerSave}. */
    public static final ClassName MVC_CONTROLLER_SAVE = ClassName.get(Packages.MVC_WR, "MvcControllerSave");

    /** {@code MvcControllerFindById}. */
    public static final ClassName MVC_CONTROLLER_FIND_BY_ID = ClassName.get(Packages.MVC_RD, "MvcControllerFindById");

    /** {@code MvcControllerExistsById}. */
    public static final ClassName MVC_CONTROLLER_EXISTS_BY_ID
        = ClassName.get(Packages.MVC_RD, "MvcControllerExistsById");

    /** {@code MvcControllerUpdateById}. */
    public static final ClassName MVC_CONTROLLER_UPDATE_BY_ID
        = ClassName.get(Packages.MVC_WR, "MvcControllerUpdateById");

    /** {@code MvcControllerPatchByIdMultiStrategy}. */
    public static final ClassName MVC_CONTROLLER_PATCH_BY_ID_MULTI_STRATEGY
        = ClassName.get(Packages.MVC_WR, "MvcControllerPatchByIdMultiStrategy");

    /** {@code Patch} sealed interface. */
    public static final ClassName PATCH = ClassName.get(Packages.CONTRACT_PATCH, "Patch");

    /** {@code PatchBinding} — a patch applier with the body type it merges from. */
    public static final ClassName PATCH_BINDING = ClassName.get(Packages.CONTRACT_PATCH, "PatchBinding");

    /** {@code MergeDtoPatch} record. */
    public static final ClassName MERGE_DTO_PATCH = ClassName.get(Packages.CONTRACT_PATCH, "MergeDtoPatch");

    /** {@code MergePatch} record (RFC 7396). */
    public static final ClassName MERGE_PATCH = ClassName.get(Packages.CONTRACT_PATCH, "MergePatch");

    /** {@code JsonPatch} record (RFC 6902). */
    public static final ClassName JSON_PATCH = ClassName.get(Packages.CONTRACT_PATCH, "JsonPatch");

    /** {@code JsonPatchOperation} record. */
    public static final ClassName JSON_PATCH_OPERATION = ClassName.get(Packages.CONTRACT_PATCH, "JsonPatchOperation");

    /** {@code JsonPatchOperation.Op} enum. */
    public static final ClassName JSON_PATCH_OP = JSON_PATCH_OPERATION.nestedClass("Op");

    /** {@code PatchApplier} SPI. */
    public static final ClassName PATCH_APPLIER = ClassName.get(Packages.CONTRACT_PATCH, "PatchApplier");

    /** {@code MappingPatchApplier} entity↔domain bridge. */
    public static final ClassName MAPPING_PATCH_APPLIER = ClassName.get(Packages.CONTRACT_PATCH, "MappingPatchApplier");

    /** {@code JsonPointers} RFC 6901 utility. */
    public static final ClassName JSON_POINTERS = ClassName.get(Packages.CONTRACT_PATCH, "JsonPointers");

    /** {@code PatchValueCoercion} JSON-tree to typed-Java coercion helper. */
    public static final ClassName PATCH_VALUE_COERCION = ClassName.get(Packages.CONTRACT_PATCH, "PatchValueCoercion");

    /** {@code PatchTestEquality} typed-equality helper for the RFC 6902 {@code test} verb. */
    public static final ClassName PATCH_TEST_EQUALITY = ClassName.get(Packages.CONTRACT_PATCH, "PatchTestEquality");

    /** {@code PatchStrategy} enum. */
    public static final ClassName PATCH_STRATEGY = ClassName.get(Packages.ANNOTATION, "PatchStrategy");

    /** {@code MergeDtoPatchParser} SPI — emitted as a per-entity injected dependency. */
    public static final ClassName MERGE_DTO_PATCH_PARSER = ClassName.get(Packages.WEB_PATCH, "MergeDtoPatchParser");

    /** {@code PatchPayloadParser} façade — the shared negotiator + merge/json parsers as one singleton. */
    public static final ClassName PATCH_PAYLOAD_PARSER = ClassName.get(Packages.WEB_PATCH, "PatchPayloadParser");

    /** {@code @Qualifier} — picks the per-entity {@code MergeDtoPatchParser} bean by name. */
    public static final ClassName QUALIFIER = ClassName.get(Packages.SPRING_BEANS_FACTORY_ANNOTATION, "Qualifier");

    /** {@code BodyDeserializer} SPI. */
    public static final ClassName BODY_DESERIALIZER = ClassName.get(Packages.WEB_PATCH, "BodyDeserializer");

    /** {@code InvalidInputException} — a request body naming something that does not exist: HTTP 400. */
    public static final ClassName INVALID_INPUT_EXCEPTION
        = ClassName.get(Packages.APP_EXCEPTION, "InvalidInputException");

    /** {@code InvalidPatchOperationException}. */
    public static final ClassName INVALID_PATCH_OPERATION_EXCEPTION
        = ClassName.get(Packages.APP_EXCEPTION, "InvalidPatchOperationException");

    /** {@code java.util.LinkedHashMap}. */
    public static final ClassName LINKED_HASH_MAP = ClassName.get(Packages.JAVA_UTIL, "LinkedHashMap");

    /** {@code java.util.Set}. */
    public static final ClassName SET = ClassName.get(Packages.JAVA_UTIL, "Set");

    /** {@code java.util.EnumSet}. */
    public static final ClassName ENUM_SET = ClassName.get(Packages.JAVA_UTIL, "EnumSet");

    /** {@code java.util.Objects}. */
    public static final ClassName OBJECTS = ClassName.get(Packages.JAVA_UTIL, "Objects");

    /** {@code MvcControllerDeleteById}. */
    public static final ClassName MVC_CONTROLLER_DELETE_BY_ID
        = ClassName.get(Packages.MVC_WR, "MvcControllerDeleteById");

    /** {@code MvcControllerRestoreById}. */
    public static final ClassName MVC_CONTROLLER_RESTORE_BY_ID
        = ClassName.get(Packages.MVC_WR, "MvcControllerRestoreById");

    /** {@code MvcControllerFindAll}. */
    public static final ClassName MVC_CONTROLLER_FIND_ALL
        = ClassName.get(Packages.MVC_PAGINATION, "MvcControllerFindAll");

    /** {@code MvcControllerFindAllFiltered}. */
    public static final ClassName MVC_CONTROLLER_FIND_ALL_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerFindAllFiltered");

    /** {@code MvcControllerCountFiltered}. */
    public static final ClassName MVC_CONTROLLER_COUNT_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerCountFiltered");

    /** {@code MvcControllerAggregateFiltered}. */
    public static final ClassName MVC_CONTROLLER_AGGREGATE_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerAggregateFiltered");

    /** {@code java.util.Map}. */
    public static final ClassName MAP = ClassName.get(Packages.JAVA_UTIL, "Map");

    /** {@code AggregateRequest} — the untyped aggregate query carrier. */
    public static final ClassName AGGREGATE_REQUEST = ClassName.get(Packages.CONTRACT_FILTER, "AggregateRequest");

    /** {@code OutputPortLink}. */
    public static final ClassName OUTPUT_PORT_LINK = ClassName.get(Packages.OP_LINK, "OutputPortLink");

    /** {@code InputPortLink}. */
    public static final ClassName INPUT_PORT_LINK = ClassName.get(Packages.IP_LINK, "InputPortLink");

    /** {@code InputAdapterLink}. */
    public static final ClassName INPUT_ADAPTER_LINK = ClassName.get(Packages.IA_LINK, "InputAdapterLink");

    /** {@code ServiceLink}. */
    public static final ClassName SERVICE_LINK = ClassName.get(Packages.SVC_LINK, "ServiceLink");

    /** {@code MvcControllerLink}. */
    public static final ClassName MVC_CONTROLLER_LINK = ClassName.get(Packages.MVC_LINK, "MvcControllerLink");

    /** {@code LinkRequest}. */
    public static final ClassName LINK_REQUEST = ClassName.get(Packages.CONTRACT_LINK, "LinkRequest");

    /** {@code JoinFactory}. */
    public static final ClassName JOIN_FACTORY = ClassName.get(Packages.CONTRACT_LINK, "JoinFactory");

    /** {@code LinkPathParams}. */
    public static final ClassName LINK_PATH_PARAMS = ClassName.get(Packages.MVC_LINK, "LinkPathParams");

    /** {@code FindAllQuery}. */
    public static final ClassName FIND_ALL_QUERY = ClassName.get(Packages.CONTRACT_PAGINATION, "FindAllQuery");

    /** {@code FilterRequest}. */
    public static final ClassName FILTER_REQUEST = ClassName.get(Packages.CONTRACT_FILTER, "FilterRequest");

    /** {@code FilterCriterion}. */
    public static final ClassName FILTER_CRITERION = ClassName.get(Packages.CONTRACT_FILTER, "FilterCriterion");

    /** {@code Operator}. */
    public static final ClassName FILTER_OPERATOR = ClassName.get(Packages.ANNOTATION, "Operator");

    /** {@code CriterionPredicateFactory} — predicate renderer reused by generated specifications utilities. */
    public static final ClassName CRITERION_PREDICATE_FACTORY
        = ClassName.get(Packages.REPO_FILTER, "CriterionPredicateFactory");

    /** {@code Specifications} — bridges the path-DSL into Spring Data {@code Specification} values. */
    public static final ClassName SPECIFICATIONS = ClassName.get(Packages.REPO_FILTER, "Specifications");

    /** {@code InverseRelationshipRegistry} — runtime registry consulted by the renderer for inverse paths. */
    public static final ClassName INVERSE_RELATIONSHIP_REGISTRY
        = ClassName.get(Packages.REPO_FILTER, "InverseRelationshipRegistry");

    /** {@code ScalarPath} — terminal path-DSL leaf with operator methods. */
    public static final ClassName SCALAR_PATH = ClassName.get(Packages.CONTRACT_FILTER_PATH, "ScalarPath");

    /** {@code RelationPath} — non-terminal path-DSL chaining node for relationships. */
    public static final ClassName RELATION_PATH = ClassName.get(Packages.CONTRACT_FILTER_PATH, "RelationPath");

    /** {@code EmbeddablePath} — non-terminal path-DSL chaining node for embeddables. */
    public static final ClassName EMBEDDABLE_PATH = ClassName.get(Packages.CONTRACT_FILTER_PATH, "EmbeddablePath");

    /** {@code PageRequest}. */
    public static final ClassName FRAMEWORK_PAGE_REQUEST = ClassName.get(Packages.CONTRACT_PAGINATION, "PageRequest");

    /** {@code Order}. */
    public static final ClassName FRAMEWORK_ORDER = ClassName.get(Packages.CONTRACT_PAGINATION, "Order");

    /** {@code Sort} (framework, not Spring Data). */
    public static final ClassName FRAMEWORK_SORT = ClassName.get(Packages.CONTRACT_PAGINATION, "Sort");

    /** {@code Page} (framework, not Spring Data). */
    public static final ClassName FRAMEWORK_PAGE = ClassName.get(Packages.CONTRACT_PAGINATION, Packages.PAGE);

    /** {@code FetchPlan} (vendor-neutral fetch-graph contract). */
    public static final ClassName FETCH_PLAN = ClassName.get(Packages.CONTRACT_PAGINATION, "FetchPlan");

    /** Spring Data pagination package (for collaborators that compose their own pagination class names). */
    public static final String REPO_PAGINATION_PACKAGE = Packages.REPO_PAGINATION;

    /** {@code DomainInvariantException} — framework 422-mapped exception. */
    public static final ClassName DOMAIN_INVARIANT_EXCEPTION
        = ClassName.get(Packages.APP_EXCEPTION, "DomainInvariantException");

    /** {@code Adaptable}. */
    public static final ClassName ADAPTABLE = ClassName.get(Packages.ADAPTER, "Adaptable");

    /** {@code BiAdaptable}. */
    public static final ClassName BI_ADAPTABLE = ClassName.get(Packages.ADAPTER, "BiAdaptable");

    /** {@code BiAdaptableResult}. */
    public static final ClassName BI_ADAPTABLE_RESULT = ClassName.get(Packages.ADAPTER, "BiAdaptableResult");

    /** {@code ResponseEntityAdapter}. */
    public static final ClassName RESPONSE_ENTITY_ADAPTER
        = ClassName.get(Packages.WEB_ADAPTER, "ResponseEntityAdapter");

    /** {@code ConditionalRequestSupport} — RFC 7232 helpers used in generated controllers / adapters. */
    public static final ClassName CONDITIONAL_REQUEST_SUPPORT
        = ClassName.get(Packages.WEB_ADAPTER, "ConditionalRequestSupport");

    /** {@code WritePreconditions} — the RFC 9110 evaluation order of the write-side preconditions. */
    public static final ClassName WRITE_PRECONDITIONS = ClassName.get(Packages.WEB_ADAPTER, "WritePreconditions");

    /** {@code CacheControlSupport} — read-path {@code Cache-Control} helpers used by generated controllers. */
    public static final ClassName CACHE_CONTROL_SUPPORT = ClassName.get(Packages.WEB_ADAPTER, "CacheControlSupport");

    /** {@code @RateLimited} — the runtime rate-limit marker stamped on generated controllers. */
    public static final ClassName RATE_LIMITED = ClassName.get(Packages.WEB_RATE_LIMIT, "RateLimited");

    /** {@code CacheControlSupport.CacheScope} — scope enum for {@link #CACHE_CONTROL_SUPPORT}. */
    public static final ClassName CACHE_SCOPE = CACHE_CONTROL_SUPPORT.nestedClass("CacheScope");

    /** {@code java.util.Optional}. */
    public static final ClassName OPTIONAL = ClassName.get(Packages.JAVA_UTIL, "Optional");

    /** {@code java.util.List}. */
    public static final ClassName LIST = ClassName.get(Packages.JAVA_UTIL, "List");

    /** {@code java.util.ArrayList}. */
    public static final ClassName ARRAY_LIST = ClassName.get(Packages.JAVA_UTIL, "ArrayList");

    /** {@code org.springframework.data.domain.Page}. */
    public static final ClassName PAGE = ClassName.get(Packages.SPRING_DATA_DOMAIN, Packages.PAGE);

    /** {@code org.springframework.data.jpa.domain.Specification}. */
    public static final ClassName SPECIFICATION = ClassName.get("org.springframework.data.jpa.domain", "Specification");

    /** {@code java.util.Collection}. */
    public static final ClassName COLLECTION = ClassName.get(Packages.JAVA_UTIL, "Collection");

    /** {@code java.util.Collections}. */
    public static final ClassName COLLECTIONS = ClassName.get(Packages.JAVA_UTIL, "Collections");

    /**
     * {@code jakarta.persistence.OrderColumn} — referenced by the {@code @ElementCollection} ordering warning check.
     */
    public static final ClassName ORDER_COLUMN = ClassName.get(Packages.JAKARTA_PERSISTENCE, "OrderColumn");

    /** {@code jakarta.persistence.ElementCollection} — referenced by the value-collection PATCH support detector. */
    public static final ClassName ELEMENT_COLLECTION = ClassName.get(Packages.JAKARTA_PERSISTENCE, "ElementCollection");

    /** {@code jakarta.persistence.EntityManager} — referenced by the singular-FK patch loader. */
    public static final ClassName ENTITY_MANAGER = ClassName.get(Packages.JAKARTA_PERSISTENCE, "EntityManager");

    /** {@code jakarta.persistence.PersistenceContext} — used to wire the {@code EntityManager} into PATCH appliers. */
    public static final ClassName PERSISTENCE_CONTEXT
        = ClassName.get(Packages.JAKARTA_PERSISTENCE, "PersistenceContext");

    /** {@code jakarta.validation.Valid} — emitted on generated controller request-body parameters. */
    public static final ClassName JAKARTA_VALID = ClassName.get(Packages.JAKARTA_VALIDATION, "Valid");

    /** {@code @Validated} — carries validation groups on a generated request body and on the controller class. */
    public static final ClassName SPRING_VALIDATED
        = ClassName.get("org.springframework.validation.annotation", "Validated");

    /** {@code org.springframework.beans.factory.ObjectProvider}. */
    public static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** {@code BulkRequest} — the envelope-bulk request wrapper. */
    public static final ClassName BULK_REQUEST = ClassName.get(Packages.CONTRACT_BULK, "BulkRequest");

    /** {@code BulkResult} — the per-item-indexed bulk-operation outcome envelope. */
    public static final ClassName BULK_RESULT = ClassName.get(Packages.CONTRACT_BULK, "BulkResult");

    /** {@code BulkResponseBody} — the vendor-neutral shaped bulk-response wire body. */
    public static final ClassName BULK_RESPONSE_BODY = ClassName.get(Packages.CONTRACT_BULK, "BulkResponseBody");

    /** {@code BulkLimits} — per-entity bulk size / safety limits. */
    public static final ClassName BULK_LIMITS = ClassName.get(Packages.CONTRACT_BULK, "BulkLimits");

    /** {@code BulkStrategy} enum. */
    public static final ClassName BULK_STRATEGY = ClassName.get(Packages.ANNOTATION, "BulkStrategy");

    /** {@code BulkOperation} enum. */
    public static final ClassName BULK_OPERATION = ClassName.get(Packages.ANNOTATION, "BulkOperation");

    /** {@code BulkSafety} enum. */
    public static final ClassName BULK_SAFETY = ClassName.get(Packages.ANNOTATION, "BulkSafety");

    /** {@code RepositorySaveAll}. */
    public static final ClassName REPOSITORY_SAVE_ALL = ClassName.get(Packages.REPO_BULK, "RepositorySaveAll");

    /** {@code RepositoryUpdateAll}. */
    public static final ClassName REPOSITORY_UPDATE_ALL = ClassName.get(Packages.REPO_BULK, "RepositoryUpdateAll");

    /** {@code RepositoryPatchAll}. */
    public static final ClassName REPOSITORY_PATCH_ALL = ClassName.get(Packages.REPO_BULK, "RepositoryPatchAll");

    /** {@code RepositoryDeleteAllById}. */
    public static final ClassName REPOSITORY_DELETE_ALL_BY_ID
        = ClassName.get(Packages.REPO_BULK, "RepositoryDeleteAllById");

    /** {@code RepositoryUpdateFiltered}. */
    public static final ClassName REPOSITORY_UPDATE_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryUpdateFiltered");

    /** {@code RepositoryPatchFiltered}. */
    public static final ClassName REPOSITORY_PATCH_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryPatchFiltered");

    /** {@code RepositoryDeleteFiltered}. */
    public static final ClassName REPOSITORY_DELETE_FILTERED
        = ClassName.get(Packages.REPO_FILTER, "RepositoryDeleteFiltered");

    /** {@code JpaFlush} — flushes the persistence context and reports a store failure as a data-access failure. */
    public static final ClassName JPA_FLUSH = ClassName.get(Packages.REPO_FILTER, "JpaFlush");

    /** {@code JpaConditionalWriter} — the runtime a JPA adapter delegates the compare-and-set write to. */
    public static final ClassName JPA_CONDITIONAL_WRITER = ClassName.get(Packages.REPO_FILTER, "JpaConditionalWriter");

    /** {@code OutputPortSaveAll}. */
    public static final ClassName OUTPUT_PORT_SAVE_ALL = ClassName.get(Packages.OP_BULK, "OutputPortSaveAll");

    /** {@code OutputPortUpdateAll}. */
    public static final ClassName OUTPUT_PORT_UPDATE_ALL = ClassName.get(Packages.OP_BULK, "OutputPortUpdateAll");

    /** {@code OutputPortPatchAll}. */
    public static final ClassName OUTPUT_PORT_PATCH_ALL = ClassName.get(Packages.OP_BULK, "OutputPortPatchAll");

    /** {@code OutputPortDeleteAllById}. */
    public static final ClassName OUTPUT_PORT_DELETE_ALL_BY_ID
        = ClassName.get(Packages.OP_BULK, "OutputPortDeleteAllById");

    /** {@code OutputPortUpdateFiltered}. */
    public static final ClassName OUTPUT_PORT_UPDATE_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortUpdateFiltered");

    /** {@code OutputPortPatchFiltered}. */
    public static final ClassName OUTPUT_PORT_PATCH_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortPatchFiltered");

    /** {@code OutputPortDeleteFiltered}. */
    public static final ClassName OUTPUT_PORT_DELETE_FILTERED
        = ClassName.get(Packages.OP_FILTER, "OutputPortDeleteFiltered");

    /** {@code OutputPortUpdateByIdIf} — the compare-and-set output port. */
    public static final ClassName OUTPUT_PORT_UPDATE_BY_ID_IF
        = ClassName.get(Packages.OP_FILTER, "OutputPortUpdateByIdIf");

    /** {@code InputPortSaveAll}. */
    public static final ClassName INPUT_PORT_SAVE_ALL = ClassName.get(Packages.IP_BULK, "InputPortSaveAll");

    /** {@code InputPortUpdateAll}. */
    public static final ClassName INPUT_PORT_UPDATE_ALL = ClassName.get(Packages.IP_BULK, "InputPortUpdateAll");

    /** {@code InputPortPatchAll}. */
    public static final ClassName INPUT_PORT_PATCH_ALL = ClassName.get(Packages.IP_BULK, "InputPortPatchAll");

    /** {@code InputPortDeleteAllById}. */
    public static final ClassName INPUT_PORT_DELETE_ALL_BY_ID
        = ClassName.get(Packages.IP_BULK, "InputPortDeleteAllById");

    /** {@code InputPortUpdateFiltered}. */
    public static final ClassName INPUT_PORT_UPDATE_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortUpdateFiltered");

    /** {@code InputPortPatchFiltered}. */
    public static final ClassName INPUT_PORT_PATCH_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortPatchFiltered");

    /** {@code InputPortDeleteFiltered}. */
    public static final ClassName INPUT_PORT_DELETE_FILTERED
        = ClassName.get(Packages.IP_FILTER, "InputPortDeleteFiltered");

    /** {@code InputAdapterSaveAll}. */
    public static final ClassName INPUT_ADAPTER_SAVE_ALL = ClassName.get(Packages.IA_BULK, "InputAdapterSaveAll");

    /** {@code InputAdapterUpdateAll}. */
    public static final ClassName INPUT_ADAPTER_UPDATE_ALL = ClassName.get(Packages.IA_BULK, "InputAdapterUpdateAll");

    /** {@code InputAdapterPatchAll}. */
    public static final ClassName INPUT_ADAPTER_PATCH_ALL = ClassName.get(Packages.IA_BULK, "InputAdapterPatchAll");

    /** {@code InputAdapterDeleteAllById}. */
    public static final ClassName INPUT_ADAPTER_DELETE_ALL_BY_ID
        = ClassName.get(Packages.IA_BULK, "InputAdapterDeleteAllById");

    /** {@code InputAdapterUpdateFiltered}. */
    public static final ClassName INPUT_ADAPTER_UPDATE_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterUpdateFiltered");

    /** {@code InputAdapterPatchFiltered}. */
    public static final ClassName INPUT_ADAPTER_PATCH_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterPatchFiltered");

    /** {@code InputAdapterDeleteFiltered}. */
    public static final ClassName INPUT_ADAPTER_DELETE_FILTERED
        = ClassName.get(Packages.IA_FILTER, "InputAdapterDeleteFiltered");

    /** {@code ServiceSaveAll}. */
    public static final ClassName SERVICE_SAVE_ALL = ClassName.get(Packages.SVC_BULK, "ServiceSaveAll");

    /** {@code ServiceUpdateAll}. */
    public static final ClassName SERVICE_UPDATE_ALL = ClassName.get(Packages.SVC_BULK, "ServiceUpdateAll");

    /** {@code ServicePatchAll}. */
    public static final ClassName SERVICE_PATCH_ALL = ClassName.get(Packages.SVC_BULK, "ServicePatchAll");

    /** {@code ServiceDeleteAllById}. */
    public static final ClassName SERVICE_DELETE_ALL_BY_ID = ClassName.get(Packages.SVC_BULK, "ServiceDeleteAllById");

    /** {@code ServiceUpdateFiltered}. */
    public static final ClassName SERVICE_UPDATE_FILTERED = ClassName.get(Packages.SVC_FILTER, "ServiceUpdateFiltered");

    /** {@code ServicePatchFiltered}. */
    public static final ClassName SERVICE_PATCH_FILTERED = ClassName.get(Packages.SVC_FILTER, "ServicePatchFiltered");

    /** {@code ServiceDeleteFiltered}. */
    public static final ClassName SERVICE_DELETE_FILTERED = ClassName.get(Packages.SVC_FILTER, "ServiceDeleteFiltered");

    /** {@code MvcControllerSaveAll}. */
    public static final ClassName MVC_CONTROLLER_SAVE_ALL = ClassName.get(Packages.MVC_BULK, "MvcControllerSaveAll");

    /** {@code MvcControllerUpdateAll}. */
    public static final ClassName MVC_CONTROLLER_UPDATE_ALL
        = ClassName.get(Packages.MVC_BULK, "MvcControllerUpdateAll");

    /** {@code MvcControllerPatchAll}. */
    public static final ClassName MVC_CONTROLLER_PATCH_ALL = ClassName.get(Packages.MVC_BULK, "MvcControllerPatchAll");

    /** {@code MvcControllerDeleteAllById}. */
    public static final ClassName MVC_CONTROLLER_DELETE_ALL_BY_ID
        = ClassName.get(Packages.MVC_BULK, "MvcControllerDeleteAllById");

    /** {@code MvcControllerUpdateFiltered}. */
    public static final ClassName MVC_CONTROLLER_UPDATE_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerUpdateFiltered");

    /** {@code MvcControllerPatchFiltered}. */
    public static final ClassName MVC_CONTROLLER_PATCH_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerPatchFiltered");

    /** {@code MvcControllerDeleteFiltered}. */
    public static final ClassName MVC_CONTROLLER_DELETE_FILTERED
        = ClassName.get(Packages.MVC_FILTER, "MvcControllerDeleteFiltered");

    /** {@code BulkQueryParams} — {@code @ModelAttribute}-bound bulk query parameters. */
    public static final ClassName BULK_QUERY_PARAMS = ClassName.get(Packages.WEB_BULK, "BulkQueryParams");

    /** {@code BulkRequestParser} — parses envelope-bulk and patch-envelope request bodies. */
    public static final ClassName BULK_REQUEST_PARSER = ClassName.get(Packages.WEB_BULK, "BulkRequestParser");

    /**
     * {@code BulkProperties} — the resolved bulk runtime configuration the generated controller layers overrides on.
     */
    public static final ClassName BULK_PROPERTIES = ClassName.get(Packages.WEB_BULK, "BulkProperties");

    /** {@code BulkPreferHeaderParser} — turns the inbound {@code Prefer:} header into bulk preferences. */
    public static final ClassName BULK_PREFER_HEADER_PARSER
        = ClassName.get(Packages.WEB_BULK, "BulkPreferHeaderParser");

    /** {@code BulkSafetyValidator} — enforces the request-level bulk safety guards. */
    public static final ClassName BULK_SAFETY_VALIDATOR = ClassName.get(Packages.WEB_BULK, "BulkSafetyValidator");

    /** {@code BulkResponseEncoder} — shapes a {@code BulkResult} into a {@code ResponseEntity}. */
    public static final ClassName BULK_RESPONSE_ENCODER = ClassName.get(Packages.WEB_BULK, "BulkResponseEncoder");

    /** {@code PatchContentTypeNegotiator} — resolves the inbound bulk-PATCH {@code Content-Type} to a strategy. */
    public static final ClassName PATCH_CONTENT_TYPE_NEGOTIATOR
        = ClassName.get(Packages.WEB_PATCH, "PatchContentTypeNegotiator");

    /** Spring {@code ConversionService} — converts envelope-supplied bulk-PATCH identifier values. */
    public static final ClassName CONVERSION_SERVICE = ClassName.get(Packages.SPRING_CORE_CONVERT, "ConversionService");

    /** {@code ScalarAssignment} — flat SQL-expressible patch assignment. */
    public static final ClassName SCALAR_ASSIGNMENT = ClassName.get(Packages.CONTRACT_PATCH, "ScalarAssignment");

    /** {@code PatchApplierHolder} — static registry the generated PATCH-filtered repository fragment reads. */
    public static final ClassName PATCH_APPLIER_HOLDER = ClassName.get(Packages.REPO_FILTER, "PatchApplierHolder");

    /** {@code HttpMethod} — Spring HTTP-method enum used to declare write affordances. */
    public static final ClassName HTTP_METHOD = ClassName.get(Packages.SPRING_HTTP, "HttpMethod");

    /** {@code @PreAuthorize}. */
    public static final ClassName PRE_AUTHORIZE
        = ClassName.get("org.springframework.security.access.prepost", "PreAuthorize");

    /** {@code SecurityContextAccessor} — gates HATEOAS edit-link + affordances on {@code @Secured} entities. */
    public static final ClassName SECURITY_CONTEXT_ACCESSOR
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "SecurityContextAccessor");

    private SpringClassNames() {

    }

    /** Package name constants used by the outer class fields (nested to avoid {@code DeclarationOrder} conflicts). */
    static final class Packages {

        /** {@code java.util} package. */
        static final String JAVA_UTIL = "java.util";

        /** {@code jakarta.persistence} package. */
        static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

        /** {@code jakarta.validation} package. */
        static final String JAKARTA_VALIDATION = "jakarta.validation";

        /** Spring stereotype package. */
        static final String SPRING_STEREOTYPE = "org.springframework.stereotype";

        /** Spring web bind annotation package. */
        static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

        /** Readable Spring Data repository package. */
        static final String REPO_RD = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable";

        /** Writable Spring Data repository package. */
        static final String REPO_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable";

        /** Readable output port package. */
        static final String OP_RD = "dev.daymor.ultimanexus.jvm.application.port.output.readable";

        /** Readable contract package. */
        static final String CONTRACT_READABLE = "dev.daymor.ultimanexus.jvm.application.contract.readable";

        /** Writable output port package. */
        static final String OP_WR = "dev.daymor.ultimanexus.jvm.application.port.output.writable";

        /** Readable service package. */
        static final String SVC_RD = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable";

        /** Writable service package. */
        static final String SVC_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable";

        /** Readable input adapter package. */
        static final String IA_RD = "dev.daymor.ultimanexus.jvm.adapter.input.readable";

        /** Writable input adapter package. */
        static final String IA_WR = "dev.daymor.ultimanexus.jvm.adapter.input.writable";

        /** Readable input port package. */
        static final String IP_RD = "dev.daymor.ultimanexus.jvm.application.port.input.readable";

        /** Writable input port package. */
        static final String IP_WR = "dev.daymor.ultimanexus.jvm.application.port.input.writable";

        /** Readable MVC controller package. */
        static final String MVC_RD = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable";

        /** Writable MVC controller package. */
        static final String MVC_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable";

        /** Core adapter package. */
        static final String ADAPTER = "dev.daymor.ultimanexus.jvm.adapter";

        /** Spring Data domain package. */
        static final String SPRING_DATA_DOMAIN = "org.springframework.data.domain";

        /** Spring HTTP package — holds {@code ResponseEntity}, {@code HttpMethod}, etc. */
        static final String SPRING_HTTP = "org.springframework.http";

        /** Framework pagination contract package. */
        static final String CONTRACT_PAGINATION = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

        /** Framework pagination output-port package. */
        static final String OP_PAGINATION = "dev.daymor.ultimanexus.jvm.application.port.output.pagination";

        /** Framework pagination input-port package. */
        static final String IP_PAGINATION = "dev.daymor.ultimanexus.jvm.application.port.input.pagination";

        /** Framework pagination input-adapter package. */
        static final String IA_PAGINATION = "dev.daymor.ultimanexus.jvm.adapter.input.pagination";

        /** Spring Data pagination repository package. */
        static final String REPO_PAGINATION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination";

        /** Spring service pagination package. */
        static final String SVC_PAGINATION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.pagination";

        /** Spring MVC pagination controller package. */
        static final String MVC_PAGINATION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination";

        /** Framework filter contract package. */
        static final String CONTRACT_FILTER = "dev.daymor.ultimanexus.jvm.application.contract.filter";

        /** Framework filter contract path-DSL sub-package. */
        static final String CONTRACT_FILTER_PATH = "dev.daymor.ultimanexus.jvm.application.contract.filter.path";

        /** Framework filter output-port package. */
        static final String OP_FILTER = "dev.daymor.ultimanexus.jvm.application.port.output.filter";

        /** Framework filter input-port package. */
        static final String IP_FILTER = "dev.daymor.ultimanexus.jvm.application.port.input.filter";

        /** Framework filter input-adapter package. */
        static final String IA_FILTER = "dev.daymor.ultimanexus.jvm.adapter.input.filter";

        /** Spring Data filter repository package. */
        static final String REPO_FILTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter";

        /** Spring service filter package. */
        static final String SVC_FILTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter";

        /** Spring MVC filter controller package. */
        static final String MVC_FILTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter";

        /** Framework link contract package. */
        static final String CONTRACT_LINK = "dev.daymor.ultimanexus.jvm.application.contract.link";

        /** Framework link output-port package. */
        static final String OP_LINK = "dev.daymor.ultimanexus.jvm.application.port.output.link";

        /** Framework link input-port package. */
        static final String IP_LINK = "dev.daymor.ultimanexus.jvm.application.port.input.link";

        /** Framework link input-adapter package. */
        static final String IA_LINK = "dev.daymor.ultimanexus.jvm.adapter.input.link";

        /** Spring service link package. */
        static final String SVC_LINK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.link";

        /** Spring MVC link controller package. */
        static final String MVC_LINK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link";

        /** Framework bulk contract package. */
        static final String CONTRACT_BULK = "dev.daymor.ultimanexus.jvm.application.contract.bulk";

        /** Framework bulk output-port package. */
        static final String OP_BULK = "dev.daymor.ultimanexus.jvm.application.port.output.bulk";

        /** Framework bulk input-port package. */
        static final String IP_BULK = "dev.daymor.ultimanexus.jvm.application.port.input.bulk";

        /** Framework bulk input-adapter package. */
        static final String IA_BULK = "dev.daymor.ultimanexus.jvm.adapter.input.bulk";

        /** Spring Data bulk repository package. */
        static final String REPO_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk";

        /** Spring service bulk package. */
        static final String SVC_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk";

        /** Spring MVC bulk controller package. */
        static final String MVC_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk";

        /** Spring web bulk cross-cutting package. */
        static final String WEB_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk";

        /** Spring core conversion-service package. */
        static final String SPRING_CORE_CONVERT = "org.springframework.core.convert";

        /** Framework patch contract package. */
        static final String CONTRACT_PATCH = "dev.daymor.ultimanexus.jvm.application.contract.patch";

        /** Framework spring web patch package. */
        static final String WEB_PATCH = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch";

        /** Framework spring web adapter package. */
        static final String WEB_ADAPTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter";

        /** Framework stack-neutral spring web rate-limit package. */
        static final String WEB_RATE_LIMIT = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit";

        /** Spring beans-factory annotation package (holds {@code @Qualifier}). */
        static final String SPRING_BEANS_FACTORY_ANNOTATION = "org.springframework.beans.factory.annotation";

        /** Framework annotation package. */
        static final String ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation";

        /** Framework application exception package. */
        static final String APP_EXCEPTION = "dev.daymor.ultimanexus.jvm.application.exception";

        /** Spring context annotation package. */
        static final String SPRING_CONTEXT_ANNOTATION = "org.springframework.context.annotation";

        /** The simple class name shared by Spring Data and framework Page types. */
        static final String PAGE = "Page";

        private Packages() {

        }
    }
}
