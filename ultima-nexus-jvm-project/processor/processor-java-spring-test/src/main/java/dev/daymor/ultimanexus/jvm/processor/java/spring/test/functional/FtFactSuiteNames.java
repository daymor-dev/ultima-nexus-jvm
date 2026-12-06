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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * The FT suite interfaces the generator mixes in only when a fact about the entity holds (a field shape, a served
 * PATCH strategy, a validator, read roles), so the test never has to skip at run time.
 *
 * @author Malcolm Rozé
 * @see    PatchSuiteGates
 * @since  0.9.0
 */
final class FtFactSuiteNames {

    /** Framework {@code FTPatchScalarJsonPatchTest}. */
    static final ClassName SCALAR_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchScalarJsonPatchTest");

    /** Framework {@code FTPatchScalarMergePatchTest}. */
    static final ClassName SCALAR_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchScalarMergePatchTest");

    /** Framework {@code FTPatchEnumJsonPatchTest}. */
    static final ClassName ENUM_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEnumJsonPatchTest");

    /** Framework {@code FTPatchEnumMergePatchTest}. */
    static final ClassName ENUM_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEnumMergePatchTest");

    /** Framework {@code FTPatchEmbeddableMergePatchTest}. */
    static final ClassName EMBEDDABLE_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEmbeddableMergePatchTest");

    /** Framework {@code FTPatchEnumPreconditionTest}. */
    static final ClassName ENUM_PRECONDITION
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEnumPreconditionTest");

    /** Framework {@code FTPatchJsonPatchByIdTest}. */
    static final ClassName BY_ID_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTPatchJsonPatchByIdTest");

    /** Framework {@code FTPatchMergePatchByIdTest}. */
    static final ClassName BY_ID_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTPatchMergePatchByIdTest");

    /** Framework {@code FTPatchIdempotencyKeyTest}. */
    static final ClassName PATCH_IDEMPOTENCY_KEY
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTPatchIdempotencyKeyTest");

    /** Framework {@code FTConditionalEtagTest}. */
    static final ClassName ETAG = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalEtagTest");

    /** Framework {@code FTConditionalEtagMutationTest}. */
    static final ClassName ETAG_MUTATION
        = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalEtagMutationTest");

    /** Framework {@code FTConditionalLastModifiedTest}. */
    static final ClassName LAST_MODIFIED
        = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalLastModifiedTest");

    /** Framework {@code FTSecuredReadRoleTest}. */
    static final ClassName SECURED_READ_ROLE
        = ClassName.get(SpringTestClassNames.FT_SECURITY_PKG, "FTSecuredReadRoleTest");

    /** Framework {@code FTOpenApiSecurityRequirementTest}. */
    static final ClassName OPENAPI_SECURITY_REQUIREMENT
        = ClassName.get(SpringTestClassNames.FT_OPENAPI_PKG, "FTOpenApiSecurityRequirementTest");

    /** Framework {@code FTPatchSetOpsTest}. */
    static final ClassName PATCH_SET_OPS
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchSetOpsTest");

    /** Framework {@code FTConditionalDeleteRequestTest}. */
    static final ClassName CONDITIONAL_DELETE
        = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalDeleteRequestTest");

    /** Framework {@code FTConditionalPatchRequestTest}. */
    static final ClassName CONDITIONAL_PATCH
        = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalPatchRequestTest");

    /** Framework {@code FTConditionalMergePatchRequestTest}. */
    static final ClassName CONDITIONAL_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_CONDITIONAL_PKG, "FTConditionalMergePatchRequestTest");

    /** Framework {@code FTBearerWriteTest}. */
    static final ClassName BEARER_WRITE = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTBearerWriteTest");

    /** Framework {@code FTFilterableNeqTest}. */
    static final ClassName FILTERABLE_NEQ
        = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableNeqTest");

    /** Framework {@code FTFilterableStartsWithTest}. */
    static final ClassName FILTERABLE_STARTS_WITH
        = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableStartsWithTest");

    /** Framework {@code FTFilterableInTest}. */
    static final ClassName FILTERABLE_IN = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableInTest");

    /** Framework {@code FTFilterableCaseInsensitiveContainsTest}. */
    static final ClassName FILTERABLE_CASE_INSENSITIVE
        = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableCaseInsensitiveContainsTest");

    /** Framework {@code FTFilterableNotContainsTest}. */
    static final ClassName FILTERABLE_NOT_CONTAINS
        = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableNotContainsTest");

    /** Framework {@code FTFilterableCountTest}. */
    static final ClassName FILTERABLE_COUNT
        = ClassName.get(SpringTestClassNames.FT_PAGINATION_PKG, "FTFilterableCountTest");

    /** Framework {@code FTUpdateByIdNotFoundTest}. */
    static final ClassName UPDATE_BY_ID_NOT_FOUND
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTUpdateByIdNotFoundTest");

    /** Framework {@code FTDeleteByIdNotFoundTest}. */
    static final ClassName DELETE_BY_ID_NOT_FOUND
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTDeleteByIdNotFoundTest");

    /** Framework {@code FTBulkSavePartialFailureTest}. */
    static final ClassName BULK_SAVE_PARTIAL_FAILURE
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTBulkSavePartialFailureTest");

    /** Framework {@code FTBulkUpdatePartialFailureTest}. */
    static final ClassName BULK_UPDATE_PARTIAL_FAILURE
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTBulkUpdatePartialFailureTest");

    /** Framework {@code FTBulkPatchPartialFailureTest}. */
    static final ClassName BULK_PATCH_PARTIAL_FAILURE
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTBulkPatchPartialFailureTest");

    /** Framework {@code FTFilteredUpdateUnfilteredTest}. */
    static final ClassName FILTERED_UPDATE_UNFILTERED
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTFilteredUpdateUnfilteredTest");

    /** Framework {@code FTFilteredPatchUnfilteredTest}. */
    static final ClassName FILTERED_PATCH_UNFILTERED
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTFilteredPatchUnfilteredTest");

    /** Framework {@code UnfilteredWriteOutcome}. */
    static final ClassName UNFILTERED_WRITE_OUTCOME
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "UnfilteredWriteOutcome");

    /** Framework {@code FTCacheNoStoreTest}. */
    static final ClassName CACHE_NO_STORE = ClassName.get(SpringTestClassNames.FT_CACHE_PKG, "FTCacheNoStoreTest");

    /** Framework {@code FTUncachedResourceTest}. */
    static final ClassName UNCACHED_RESOURCE
        = ClassName.get(SpringTestClassNames.FT_CACHE_PKG, "FTUncachedResourceTest");

    /** Framework {@code FTHateoasEditLinkTest}. */
    static final ClassName HATEOAS_EDIT_LINK
        = ClassName.get(SpringTestClassNames.FT_HATEOAS_PKG, "FTHateoasEditLinkTest");

    /** Framework {@code FTHateoasEmbeddedTest}. */
    static final ClassName HATEOAS_EMBEDDED
        = ClassName.get(SpringTestClassNames.FT_HATEOAS_PKG, "FTHateoasEmbeddedTest");

    /** Framework {@code FTRelationshipTraversalCollectionTest}. */
    static final ClassName TRAVERSAL_COLLECTION
        = ClassName.get(SpringTestClassNames.FT_RELATIONSHIP_TRAVERSAL_PKG, "FTRelationshipTraversalCollectionTest");

    /** Framework {@code FTAggregateFilterCompositionTest}. */
    static final ClassName AGGREGATE_FILTER_COMPOSITION
        = ClassName.get(SpringTestClassNames.FT_AGGREGATE_PKG, "FTAggregateFilterCompositionTest");

    /** Framework {@code FTOpenApiNoSecurityRequirementTest}. */
    static final ClassName OPENAPI_NO_REQUIREMENT
        = ClassName.get(SpringTestClassNames.FT_OPENAPI_PKG, "FTOpenApiNoSecurityRequirementTest");

    /** Framework {@code FTPatchEmbeddableOpsJsonPatchTest}. */
    static final ClassName EMBEDDABLE_OPS_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEmbeddableOpsJsonPatchTest");

    /** Framework {@code FTPatchEmbeddableOpsMergePatchTest}. */
    static final ClassName EMBEDDABLE_OPS_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchEmbeddableOpsMergePatchTest");

    /** Framework {@code FTPatchNestedCollectionOpsJsonPatchTest}. */
    static final ClassName NESTED_COLLECTION_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchNestedCollectionOpsJsonPatchTest");

    /** Framework {@code FTPatchNestedCollectionOpsMergePatchTest}. */
    static final ClassName NESTED_COLLECTION_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchNestedCollectionOpsMergePatchTest");

    /** Framework {@code FTPatchRelationshipRejectionJsonPatchTest}. */
    static final ClassName REL_REJECTION_JSON_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchRelationshipRejectionJsonPatchTest");

    /** Framework {@code FTPatchRelationshipRejectionMergePatchTest}. */
    static final ClassName REL_REJECTION_MERGE_PATCH
        = ClassName.get(SpringTestClassNames.FT_PATCH_STRATEGY_PKG, "FTPatchRelationshipRejectionMergePatchTest");

    private FtFactSuiteNames() {

        // Not instantiable
    }
}
