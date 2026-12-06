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

import com.squareup.javapoet.ClassName;

/**
 * The types a generated GraphQL resolver references.
 *
 * <p>
 * Centralised here rather than written inline at each emission site so
 * that a package move is one edit, and so the generator never carries a
 * bare package string.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GraphQlControllerClassGenerator
 * @since  0.9.0
 */
final class GraphQlStackClassNames {

    /** The Spring for GraphQL annotation package. */
    private static final String GRAPHQL_ANNOTATION_PACKAGE = "org.springframework.graphql.data.method.annotation";

    /** The framework's GraphQL resolver-support package. */
    private static final String GRAPHQL_SUPPORT_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql";

    /** The neutral GraphQL contract package. */
    private static final String GRAPHQL_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.graphql";

    /** The change-feed contract package the subscription reads from. */
    private static final String CHANGEFEED_CONTRACT_PACKAGE
        = "dev.daymor.ultimanexus.jvm.application.contract.changefeed";

    /** The pagination-contract package a list query builds its request from. */
    private static final String PAGINATION_CONTRACT_PACKAGE
        = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

    /** The tenancy-contract package scoping a subscription. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** Maps a method to a root {@code Query} field. */
    static final ClassName QUERY_MAPPING = ClassName.get(GRAPHQL_ANNOTATION_PACKAGE, "QueryMapping");

    /** Maps a method to a root {@code Mutation} field. */
    static final ClassName MUTATION_MAPPING = ClassName.get(GRAPHQL_ANNOTATION_PACKAGE, "MutationMapping");

    /** Maps a method to a root {@code Subscription} field. */
    static final ClassName SUBSCRIPTION_MAPPING = ClassName.get(GRAPHQL_ANNOTATION_PACKAGE, "SubscriptionMapping");

    /** Binds a resolver parameter to a named GraphQL argument. */
    static final ClassName ARGUMENT = ClassName.get(GRAPHQL_ANNOTATION_PACKAGE, "Argument");

    /** Renders a framework page as a cursor connection. */
    static final ClassName CONNECTION_ASSEMBLER = ClassName.get(GRAPHQL_SUPPORT_PACKAGE, "ConnectionAssembler");

    /** Serves a subscription from the entity's committed change feed. */
    static final ClassName SUBSCRIPTION_BRIDGE = ClassName.get(GRAPHQL_SUPPORT_PACKAGE, "GraphQlSubscriptionBridge");

    /** The cursor-paginated result a list field returns. */
    static final ClassName CONNECTION = ClassName.get(GRAPHQL_CONTRACT_PACKAGE, "Connection");

    /** The neutral reading of the cursor-paging arguments. */
    static final ClassName CONNECTION_REQUEST = ClassName.get(GRAPHQL_CONTRACT_PACKAGE, "ConnectionRequest");

    /** The page request a list query builds. */
    static final ClassName PAGE_REQUEST = ClassName.get(PAGINATION_CONTRACT_PACKAGE, "PageRequest");

    /** The ordering a list query applies. */
    static final ClassName ORDER = ClassName.get(PAGINATION_CONTRACT_PACKAGE, "Order");

    /** The change a subscription emits. */
    static final ClassName CHANGE_EVENT = ClassName.get(CHANGEFEED_CONTRACT_PACKAGE, "ChangeEvent");

    /** The current-tenant seam scoping a subscription. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    /** Maps a method to a field resolved once for a whole page of parents. */
    static final ClassName BATCH_MAPPING = ClassName.get(GRAPHQL_ANNOTATION_PACKAGE, "BatchMapping");

    /** Groups a batched relationship's rows back onto their parents. */
    static final ClassName RELATIONSHIP_BATCH_LOADER
        = ClassName.get(GRAPHQL_SUPPORT_PACKAGE, "RelationshipBatchLoader");

    private GraphQlStackClassNames() {

        // Not instantiable
    }
}
