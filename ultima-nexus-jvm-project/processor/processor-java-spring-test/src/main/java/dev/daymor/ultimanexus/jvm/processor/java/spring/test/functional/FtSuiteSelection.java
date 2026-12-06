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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Chooses the FT suite interfaces an entity's generated functional test
 * mixes in, from the surface its controller serves and the plans that
 * shape it.
 *
 * {@snippet :
 *
 * final List<ClassName> suites
 *     = FtSuiteSelection.interfaces(metadata, flags, queryConfig, plans, asyncConfig, capabilities);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtSuiteSelection {

    private FtSuiteSelection() {

        // Not instantiable
    }

    private static void addBulkInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final AsyncConfig asyncConfig) {

        addIf(interfaces, BulkSaveAccessMethods.applies(metadata, flags),
            asyncOrSync(asyncConfig, AsyncOperation.SAVE_ALL, SpringTestClassNames.FT_ASYNC_BULK_SAVE_TEST,
                SpringTestClassNames.FT_BULK_SAVE_TEST));
        addIf(interfaces, BulkUpdateAccessMethods.applies(metadata, flags), SpringTestClassNames.FT_BULK_UPDATE_TEST);
        addIf(interfaces, BulkPatchAccessMethods.applies(metadata, flags), SpringTestClassNames.FT_BULK_PATCH_TEST);
        addIf(interfaces, BulkDeleteAccessMethods.applies(metadata, flags), BulkDeleteAccessMethods.suite(metadata));

        if (FilteredWriteAccessMethods.applies(metadata, flags, queryConfig)) {

            addIf(interfaces, FilteredWriteAccessMethods.updateApplies(metadata, flags, queryConfig),
                SpringTestClassNames.FT_FILTERED_UPDATE_TEST);
            addIf(interfaces, FilteredWriteAccessMethods.patchApplies(metadata, flags, queryConfig),
                SpringTestClassNames.FT_FILTERED_PATCH_TEST);
            addIf(interfaces, flags.bulk().hasFilteredDelete(), SpringTestClassNames.FT_FILTERED_DELETE_TEST);
        }
    }

    /**
     * The FT suites the entity's generated test mixes in, in the order they are declared.
     *
     * @param  metadata      the entity.
     * @param  flags         the surface the entity's controller serves.
     * @param  queryConfig   the entity's query configuration.
     * @param  plans         the read-side plans.
     * @param  asyncConfig   the entity's async-operation configuration.
     * @param  capabilities  the capability configurations.
     * @param  securityRoles the resolved {@code @Secured} roles.
     * @return               the suite interfaces.
     */
    static List<ClassName> interfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final ReadSidePlans plans, final AsyncConfig asyncConfig, final FtCapabilityConfigs capabilities,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        final List<ClassName> interfaces = new ArrayList<>();
        addIf(interfaces, FtStoreCleanup.cleansThroughEntityManagerFactory(metadata),
            SpringTestClassNames.FT_JPA_TEST_BASE);
        addByIdAndWriteInterfaces(interfaces, metadata, flags, queryConfig, plans, asyncConfig, capabilities);
        addQueryInterfaces(interfaces, metadata, flags, queryConfig, plans);
        addCacheAndSecurityInterfaces(interfaces, metadata, flags, capabilities, securityRoles);
        addContractInterfaces(interfaces, metadata, flags, plans, capabilities);
        return interfaces;
    }

    private static void addByIdAndWriteInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final ReadSidePlans plans, final AsyncConfig asyncConfig,
        final FtCapabilityConfigs capabilities) {

        addIf(interfaces, flags.reads().hasFindById(), SpringTestClassNames.FT_FIND_BY_ID_TEST);
        addIf(interfaces, flags.reads().hasExistsById(), SpringTestClassNames.FT_EXISTS_BY_ID_TEST);
        addIf(interfaces, BusinessKeyAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_BUSINESS_KEY_LOOKUP_TEST);
        addIf(interfaces, flags.writes().hasSave(), asyncOrSync(asyncConfig, AsyncOperation.SAVE,
            SpringTestClassNames.FT_ASYNC_SAVE_TEST, SpringTestClassNames.FT_SAVE_TEST));
        addIf(interfaces, flags.writes().hasUpdateById(), SpringTestClassNames.FT_UPDATE_BY_ID_TEST);
        addIf(interfaces, flags.writes().hasUpdateById() && storeBacked(metadata),
            FtFactSuiteNames.UPDATE_BY_ID_NOT_FOUND);
        addIf(interfaces, PatchAccessMethods.applies(metadata, flags), SpringTestClassNames.FT_PATCH_BY_ID_TEST);
        addIf(interfaces, PatchSuiteGates.byIdJsonPatch(metadata, flags), FtFactSuiteNames.BY_ID_JSON_PATCH);
        addIf(interfaces, PatchSuiteGates.byIdMergePatch(metadata, flags), FtFactSuiteNames.BY_ID_MERGE_PATCH);
        addIf(interfaces, PatchSuiteGates.idempotencyKey(metadata, flags), FtFactSuiteNames.PATCH_IDEMPOTENCY_KEY);
        addPatchInterfaces(interfaces, metadata, flags, plans);
        addIf(interfaces, flags.writes().hasDeleteById(), SpringTestClassNames.FT_DELETE_BY_ID_TEST);
        addIf(interfaces, flags.writes().hasDeleteById() && storeBacked(metadata),
            FtFactSuiteNames.DELETE_BY_ID_NOT_FOUND);
        addIf(interfaces, FtMixinGates.softDeleteRestoreApplies(metadata, flags),
            SpringTestClassNames.FT_SOFT_DELETE_RESTORE_TEST);
        addBulkInterfaces(interfaces, metadata, flags, queryConfig, asyncConfig);
        interfaces.addAll(
            BulkDeferredFailureAccessMethods.interfaces(metadata, flags, capabilities.guardedModel(), asyncConfig));
        interfaces.addAll(UnfilteredWriteAccessMethods.interfaces(metadata, flags, queryConfig));
    }

    private static void addQueryInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final ReadSidePlans plans) {

        // FT_CURSOR_PAGINATION_TEST extends FT_FIND_ALL_TEST, so mixing it in brings the raw paginated findAll
        // suite plus the cursor walk / round-trip / past-end suite in a single interface.
        addIf(interfaces, emitsRawFindAll(flags), SpringTestClassNames.FT_CURSOR_PAGINATION_TEST);
        addIf(interfaces, FilterableAccessMethods.applies(metadata, flags, queryConfig),
            SpringTestClassNames.FT_FILTERABLE_FIND_ALL_TEST);
        interfaces.addAll(FilterableSuiteGates.interfaces(metadata, flags, queryConfig));
        addIf(interfaces, AggregateAccessMethods.applies(flags, plans.aggregate()),
            SpringTestClassNames.FT_AGGREGATE_TEST);
        addIf(interfaces, AggregateAccessMethods.filterCompositionApplies(flags, plans.aggregate()),
            FtFactSuiteNames.AGGREGATE_FILTER_COMPOSITION);
        addIf(interfaces, FullTextSearchAccessMethods.applies(flags, plans.search()),
            SpringTestClassNames.FT_FULL_TEXT_SEARCH_TEST);
        addIf(interfaces, OnTheFlyFieldsAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_ON_THE_FLY_FIELDS_TEST);
        addIf(interfaces, ProjectionAccessMethods.applies(plans.projections()),
            SpringTestClassNames.FT_NAMED_PROJECTIONS_TEST);
        addIf(interfaces, ProjectionAccessMethods.countsStatements(metadata, plans.projections()),
            SpringTestClassNames.FT_NAMED_PROJECTION_STATEMENT_COUNT_TEST);
        addIf(interfaces, ExpandAccessMethods.applies(metadata, flags), SpringTestClassNames.FT_EXPAND_TEST);
        addIf(interfaces, CountAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_COUNT_QUERY_STATISTICS_TEST);
        addIf(interfaces, ObservabilityAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_OBSERVABILITY_TEST);
        interfaces.addAll(RateLimitAccessMethods.interfaces(metadata, flags));
        addIf(interfaces, flags.reads().hasFindAll(), SpringTestClassNames.FT_CORRELATION_ID_TEST);
        addIf(interfaces, RelationshipLinkAccessMethods.applies(metadata),
            SpringTestClassNames.FT_RELATIONSHIP_LINK_TEST);
        addIf(interfaces, RelationshipLinkAccessMethods.findLinkedApplies(metadata),
            SpringTestClassNames.FT_RELATIONSHIP_FIND_LINKED_TEST);
        interfaces.addAll(SubResourceAccessMethods.interfaces(metadata, flags, queryConfig));
        interfaces.addAll(ChildrenCreationAccessMethods.interfaces(plans.relations().childrenCreation()));
        addIf(interfaces, RelationshipTraversalAccessMethods.applies(metadata, flags, queryConfig, plans.relations()),
            SpringTestClassNames.FT_RELATIONSHIP_TRAVERSAL_TEST);
        addIf(interfaces, RelationshipTraversalAccessMethods.collectionElementApplies(metadata, flags, queryConfig,
            plans.relations()), FtFactSuiteNames.TRAVERSAL_COLLECTION);
        addIf(interfaces, RelationshipPatchAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_RELATIONSHIP_PATCH_TEST);
    }

    private static void addCacheAndSecurityInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final FtCapabilityConfigs capabilities, final SecurityRolesResolver.SecurityRoles securityRoles) {

        addConditionalReadInterfaces(interfaces, flags);
        addConditionalWriteInterfaces(interfaces, metadata, flags);
        // Every assertion in the cache suites is made against the collection endpoint, so an entity whose operation
        // set excludes findAll — a read-only stack exposing only findById — has nothing for them to request.
        CacheAccessMethods.controlSuite(flags, capabilities.cacheControl()).ifPresent(interfaces::add);
        addIf(interfaces, flags.hasCacheStatistics(), SpringTestClassNames.FT_CACHE_STATISTICS_ACTUATOR_TEST);
        addIf(interfaces, flags.contract().isSecured(), SpringTestClassNames.FT_SECURED_ACCESS_TEST);
        addIf(interfaces, flags.contract().isSecured() && flags.writes().hasSave(), FtFactSuiteNames.BEARER_WRITE);
        addIf(interfaces, SecuredAccessMethods.readRoleApplies(flags, securityRoles),
            FtFactSuiteNames.SECURED_READ_ROLE);
        interfaces.addAll(TenantIsolationSuites.interfaces(metadata, flags));
        interfaces.addAll(FtMixinGates.capabilityInterfaces(metadata, flags, capabilities));
    }

    private static void addContractInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final ReadSidePlans plans, final FtCapabilityConfigs capabilities) {

        addIf(interfaces, HateoasAccessMethods.applies(flags), SpringTestClassNames.FT_HATEOAS_LINKS_TEST);
        addIf(interfaces, HateoasAccessMethods.applies(flags), FtFactSuiteNames.HATEOAS_EDIT_LINK);
        addIf(interfaces, HateoasAccessMethods.embeddedApplies(flags), FtFactSuiteNames.HATEOAS_EMBEDDED);
        addIf(interfaces,
            HateoasRelationshipLinkAccessMethods.applies(metadata, flags, plans.relations().hateoasRelLink()),
            SpringTestClassNames.FT_HATEOAS_RELATIONSHIP_LINKS_TEST);
        addIf(interfaces, CorsAccessMethods.applies(plans.cors()), SpringTestClassNames.FT_CORS_PREFLIGHT_TEST);
        addIf(interfaces, OpenApiDeprecationAccessMethods.applies(flags),
            SpringTestClassNames.FT_OPENAPI_DEPRECATION_TEST);
        addIf(interfaces, OpenApiVaryAccessMethods.applies(flags), SpringTestClassNames.FT_OPENAPI_VARY_HEADER_TEST);
        addIf(interfaces, OpenApiStatusMatrixAccessMethods.applies(flags),
            SpringTestClassNames.FT_OPENAPI_STATUS_MATRIX_TEST);
        addIf(interfaces, openApiSecurityApplies(flags) && capabilities.apiSecurityDeclared(),
            FtFactSuiteNames.OPENAPI_SECURITY_REQUIREMENT);
        addIf(interfaces, openApiSecurityApplies(flags) && !capabilities.apiSecurityDeclared(),
            FtFactSuiteNames.OPENAPI_NO_REQUIREMENT);
        addIf(interfaces, ExceptionHandlerAccessMethods.applies(flags), SpringTestClassNames.FT_EXCEPTION_HANDLER_TEST);
        addIf(interfaces, DisabledOperationAccessMethods.applies(flags),
            SpringTestClassNames.FT_DISABLED_OPERATION_TEST);
        addIf(interfaces, IdempotencyAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_IDEMPOTENCY_KEY_TEST);
        interfaces.addAll(ActionAccessMethods.mixins(metadata, flags));
        interfaces.addAll(WriteContractSuites.mixins(metadata, flags));
    }

    private static boolean openApiSecurityApplies(final ControllerSurfaceFlags flags) {

        return OpenApiStatusMatrixAccessMethods.applies(flags) && flags.contract().isSecured();
    }

    // An entity whose writes are fulfilled by a side effect (a model, an HTTP service, a message producer) has no
    // store to resolve an id against, so its update and delete handlers cannot answer 404 for a missing one.
    private static boolean storeBacked(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasRelationalStore();
    }

    private static
        void addConditionalReadInterfaces(final List<ClassName> interfaces, final ControllerSurfaceFlags flags) {

        addIf(interfaces, ConditionalRequestAccessMethods.readApplies(flags),
            SpringTestClassNames.FT_CONDITIONAL_REQUEST_TEST);
        addIf(interfaces, ConditionalRequestAccessMethods.etagApplies(flags), FtFactSuiteNames.ETAG);
        addIf(interfaces, ConditionalRequestAccessMethods.etagMutationApplies(flags), FtFactSuiteNames.ETAG_MUTATION);
        addIf(interfaces, ConditionalRequestAccessMethods.lastModifiedApplies(flags), FtFactSuiteNames.LAST_MODIFIED);
    }

    private static void addConditionalWriteInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        addIf(interfaces, ConditionalWriteAccessMethods.applies(metadata, flags),
            SpringTestClassNames.FT_CONDITIONAL_WRITE_REQUEST_TEST);
        addIf(interfaces, ConditionalWriteAccessMethods.deleteApplies(metadata, flags),
            FtFactSuiteNames.CONDITIONAL_DELETE);
        addIf(interfaces, ConditionalWriteAccessMethods.patchApplies(metadata, flags),
            FtFactSuiteNames.CONDITIONAL_PATCH);
        addIf(interfaces, ConditionalWriteAccessMethods.mergePatchApplies(metadata, flags),
            FtFactSuiteNames.CONDITIONAL_MERGE_PATCH);
    }

    private static void addPatchInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final ReadSidePlans plans) {

        addIf(interfaces, PatchSuiteGates.scalarJsonPatch(metadata, flags), FtFactSuiteNames.SCALAR_JSON_PATCH);
        addIf(interfaces, PatchSuiteGates.scalarMergePatch(metadata, flags), FtFactSuiteNames.SCALAR_MERGE_PATCH);
        addIf(interfaces, PatchSuiteGates.enumJsonPatch(metadata, flags, plans.patchStrategy()),
            FtFactSuiteNames.ENUM_JSON_PATCH);
        addIf(interfaces, PatchSuiteGates.enumMergePatch(metadata, flags, plans.patchStrategy()),
            FtFactSuiteNames.ENUM_MERGE_PATCH);
        addIf(interfaces, PatchSuiteGates.embeddableMergePatch(metadata, flags, plans.patchStrategy()),
            FtFactSuiteNames.EMBEDDABLE_MERGE_PATCH);
        addIf(interfaces, PatchStrategyAccessMethods.orderedApplies(metadata, flags, plans.patchStrategy()),
            SpringTestClassNames.FT_PATCH_COLLECTION_OPS_TEST);
        addIf(interfaces, PatchStrategyAccessMethods.unorderedApplies(metadata, flags, plans.patchStrategy()),
            FtFactSuiteNames.PATCH_SET_OPS);
        addIf(interfaces, PatchSuiteGates.preconditionJsonPatch(metadata, flags),
            SpringTestClassNames.FT_PATCH_TEST_PRECONDITION_TEST);
        addIf(interfaces, PatchSuiteGates.preconditionEnum(metadata, flags, plans.patchStrategy()),
            FtFactSuiteNames.ENUM_PRECONDITION);
        final PatchStrategyPlan strategy = plans.patchStrategy();
        addIf(interfaces, PatchExtraSuiteGates.moveCopy(metadata, flags, strategy),
            SpringTestClassNames.FT_PATCH_MOVE_COPY_OPS_TEST);
        addIf(interfaces, PatchExtraSuiteGates.embeddableOpsJsonPatch(metadata, flags, strategy),
            FtFactSuiteNames.EMBEDDABLE_OPS_JSON_PATCH);
        addIf(interfaces, PatchExtraSuiteGates.embeddableOpsMergePatch(metadata, flags, strategy),
            FtFactSuiteNames.EMBEDDABLE_OPS_MERGE_PATCH);
        addIf(interfaces, PatchExtraSuiteGates.relationshipRejectionJsonPatch(metadata, flags, strategy),
            FtFactSuiteNames.REL_REJECTION_JSON_PATCH);
        addIf(interfaces, PatchExtraSuiteGates.relationshipRejectionMergePatch(metadata, flags, strategy),
            FtFactSuiteNames.REL_REJECTION_MERGE_PATCH);
        addIf(interfaces, PatchExtraSuiteGates.nestedCollectionJsonPatch(metadata, flags, strategy),
            FtFactSuiteNames.NESTED_COLLECTION_JSON_PATCH);
        addIf(interfaces, PatchExtraSuiteGates.nestedCollectionMergePatch(metadata, flags, strategy),
            FtFactSuiteNames.NESTED_COLLECTION_MERGE_PATCH);
        addIf(interfaces, SplitDtoAccessMethods.applies(flags, plans.splitDto()),
            SpringTestClassNames.FT_SPLIT_DTO_TEST);
    }

    /**
     * Whether the raw paginated find-all suite applies to the entity.
     *
     * @param  flags the surface the entity's controller serves.
     * @return       {@code true} when the collection answers in the framework's raw page envelope.
     */
    static boolean emitsRawFindAll(final ControllerSurfaceFlags flags) {

        // FT_FIND_ALL_TEST asserts the raw paginated wire shape ($.content / $.pageRequest). A HATEOAS-enabled
        // entity returns a HAL PagedModel ($._embedded / $.page) and a cursor-mode entity a CursoredPage, so the
        // raw-shape suite is skipped for both — those collection surfaces need a hand-written FT subclass. An
        // @EmbeddedId entity (composite key or strongly-typed id) IS supported: its cursor keyset is flattened to
        // the embeddable's inner scalar columns via the generated CursorIdCodec, so keyset pagination round-trips.
        return flags.reads().hasFindAll()
            && !flags.reads().hasCursorPagination()
            && !flags.behaviour().isHateoasEnabled();
    }

    private static void addIf(final List<ClassName> sink, final boolean condition, final ClassName candidate) {

        if (condition) {

            sink.add(candidate);
        }
    }

    private static ClassName asyncOrSync(
        final AsyncConfig asyncConfig, final AsyncOperation operation, final ClassName asyncMixin,
        final ClassName syncMixin) {

        if (asyncConfig.isAsync(operation)) {

            return asyncMixin;
        }
        return syncMixin;
    }
}
