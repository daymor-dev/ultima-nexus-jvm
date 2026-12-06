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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * An entity checked by {@link GraphQlExposurePrecondition}, built up one
 * declaration at a time.
 *
 * @param  adapterPlan the entity's adapter plan.
 * @param  security    its security configuration.
 * @param  flags       its persistence flags.
 * @param  typology    its DTO typology.
 * @param  properties  its properties.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
record GraphQlExposureFixture(
    AdapterPlan adapterPlan, SecurityConfig security, PersistenceFlags flags, DtoTypology typology,
    List<PropertyDescriptor> properties) {

    /** The package every fixture lives in. */
    static final String PACKAGE_NAME = "com.example";

    /** The related entity's simple name. */
    static final String RELATED_NAME = "Customer";

    /** The relationship field on the fixture entity. */
    static final String RELATION_FIELD = "customer";

    /** The fixture entity's simple name. */
    private static final String ENTITY_NAME = "Order";

    /** The suffix of a generated persistence type. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The fixture entity's identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /**
     * Starts an unsecured fixture on the given plan.
     *
     * @param  plan the entity's adapter plan.
     * @return      the fixture.
     */
    static GraphQlExposureFixture of(final AdapterPlan plan) {

        return new GraphQlExposureFixture(plan, SecurityConfig.disabled(), PersistenceFlags.NONE, DtoTypology.SAME,
            List.of());
    }

    /**
     * Returns a plan publishing a GraphQL surface over JPA.
     *
     * @return the plan.
     */
    static AdapterPlan graphQlPlan() {

        return plan(EnumSet.of(OutputAdapterKind.JPA));
    }

    /**
     * Returns a plan publishing a GraphQL surface over the given outputs.
     *
     * @param  outputs the output adapters.
     * @return         the plan.
     */
    static AdapterPlan plan(final Set<OutputAdapterKind> outputs) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), outputs, EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
    }

    /**
     * Returns a security configuration with the given read and write roles.
     *
     * @param  readRoles  the read roles.
     * @param  writeRoles the write roles.
     * @return            the configuration.
     */
    static SecurityConfig roles(final List<String> readRoles, final List<String> writeRoles) {

        return security(new SecurityRoleMatrix(readRoles, writeRoles, List.of()), SecurityPreAuthConfig.none(), false);
    }

    /**
     * Returns an enabled security configuration.
     *
     * @param  matrix      the role matrix.
     * @param  preAuth     the per-operation expressions.
     * @param  fieldAccess whether field-level authorisation is on.
     * @return             the configuration.
     */
    static SecurityConfig security(
        final SecurityRoleMatrix matrix, final SecurityPreAuthConfig preAuth, final boolean fieldAccess) {

        return new SecurityConfig(true, matrix, preAuth, fieldAccess, CsrfMode.DISABLED, SecurityCorsConfig.inherit(),
            Map.of());
    }

    /**
     * Runs the precondition against the fixture.
     *
     * @param  environment the environment diagnostics are reported through.
     * @return             whether the fixture was accepted.
     */
    boolean check(final FakeSourceEnvironment environment) {

        return GraphQlExposurePrecondition.check(build(),
            FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    GraphQlExposureFixture withSecurity(final SecurityConfig value) {

        return new GraphQlExposureFixture(adapterPlan, value, flags, typology, properties);
    }

    GraphQlExposureFixture withFlags(final PersistenceFlags value) {

        return new GraphQlExposureFixture(adapterPlan, security, value, typology, properties);
    }

    GraphQlExposureFixture withTypology(final DtoTypology value) {

        return new GraphQlExposureFixture(adapterPlan, security, flags, value, properties);
    }

    GraphQlExposureFixture withRelationship() {

        final ClassName target = ClassName.get(PACKAGE_NAME, RELATED_NAME);
        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, RELATED_NAME + ENTITY_SUFFIX), target, "");
        return new GraphQlExposureFixture(adapterPlan, security, flags, typology,
            List.of(new PropertyDescriptor(RELATION_FIELD, target, List.of(), false, false, false, relationship)));
    }

    GraphQlExposureFixture withManyToManyCollection() {

        final ClassName target = ClassName.get(PACKAGE_NAME, RELATED_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, RELATED_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(true, "purchases", "", false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        return new GraphQlExposureFixture(adapterPlan, security, flags, typology,
            List.of(new PropertyDescriptor(RELATION_FIELD, target, List.of(), false, false, false, relationship)));
    }

    private EntityMetadata build() {

        final DtoContext defaults = DtoContext.DEFAULT;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .adapterPlan(adapterPlan)
            .build();
    }
}
