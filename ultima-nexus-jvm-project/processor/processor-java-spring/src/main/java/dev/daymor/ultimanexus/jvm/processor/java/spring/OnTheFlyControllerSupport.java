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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Code-generation helper that wires the on-the-fly
 * {@code ?fields=} controller surface into the generated
 * {@code {Entity}Controller}: the appropriate find-all + find-by-id
 * superinterfaces, the four (or five) constructor-injected
 * dependencies, and the matching getter overrides.
 *
 * <p>
 * Centralising the emission here keeps
 * {@link ControllerClassGenerator} focused on dispatch decisions
 * and not the mechanical wiring shape. The decision points are:
 * </p>
 * <ul>
 * <li>{@code @Queryable} present on the entity → emit the find-by-id
 * on-the-fly superinterface + the {@code MvcControllerFindAllOnTheFlyProjected}
 * (when {@code filterable = false}) or
 * {@code MvcControllerFindAllFilteredOnTheFlyProjected} (when
 * {@code filterable = true}). Spring MVC must see exactly one
 * {@code @GetMapping(value = {"","/"}, params = "fields")} handler at
 * the route, hence the either/or, never both.</li>
 * <li>Filtered branch additionally injects an
 * {@code OnTheFlyFilterSpecBuilder<{Entity}Entity>} bean (emitted as
 * a {@code @Bean} by the per-entity
 * {@code EntityOnTheFlyFilterSpecBuilderBeanGenerator}).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    ControllerClassGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.LongVariable")
final class OnTheFlyControllerSupport {

    /** FQN of the {@code spring-data-projection} package. */
    static final String SPRING_DATA_PROJECTION_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection";

    /** FQN of the {@code spring-web-mvc-projection} package. */
    static final String SPRING_WEB_MVC_PROJECTION_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection";

    /** FQN of the {@code jakarta.persistence} package. */
    static final String JAKARTA_PERSISTENCE_PACKAGE = "jakarta.persistence";

    /** {@code OnTheFlyFilterSpecBuilder}. */
    static final ClassName ON_THE_FLY_FILTER_SPEC_BUILDER
        = ClassName.get(SPRING_WEB_MVC_PROJECTION_PACKAGE, "OnTheFlyFilterSpecBuilder");

    /** {@code OnTheFlyProjectionResolver}. */
    static final ClassName ON_THE_FLY_PROJECTION_RESOLVER
        = ClassName.get(SPRING_DATA_PROJECTION_PACKAGE, "OnTheFlyProjectionResolver");

    /** FQN of the {@code application-contract-projection} package. */
    static final String CONTRACT_PROJECTION_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.projection";

    /** {@code ProjectionLeafRegistries}, in the contract module every stack depends on. */
    static final ClassName PROJECTION_LEAF_REGISTRIES
        = ClassName.get(CONTRACT_PROJECTION_PACKAGE, "ProjectionLeafRegistries");

    /** {@code jakarta.persistence.EntityManager}. */
    static final ClassName ENTITY_MANAGER = ClassName.get(JAKARTA_PERSISTENCE_PACKAGE, "EntityManager");

    /** {@code RestrictedFieldRegistry} — vendor-neutral SPI consulted by the on-the-fly authorisation gate. */
    static final ClassName RESTRICTED_FIELD_REGISTRY
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "RestrictedFieldRegistry");

    /** {@code MvcControllerFindByIdOnTheFlyProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_BY_ID_ON_THE_FLY_PROJECTED
        = ClassName.get(SPRING_WEB_MVC_PROJECTION_PACKAGE, "MvcControllerFindByIdOnTheFlyProjected");

    /** {@code MvcControllerFindAllOnTheFlyProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_ALL_ON_THE_FLY_PROJECTED
        = ClassName.get(SPRING_WEB_MVC_PROJECTION_PACKAGE, "MvcControllerFindAllOnTheFlyProjected");

    /** {@code MvcControllerFindAllFilteredOnTheFlyProjected}. */
    private static final ClassName MVC_CONTROLLER_FIND_ALL_FILTERED_ON_THE_FLY_PROJECTED
        = ClassName.get(SPRING_WEB_MVC_PROJECTION_PACKAGE, "MvcControllerFindAllFilteredOnTheFlyProjected");

    /** {@code java.lang.Class}. */
    private static final ClassName CLASS_CLASS = ClassName.get(Class.class);

    /** Constructor / field name for the on-the-fly resolver bean. */
    private static final String RESOLVER_FIELD = "onTheFlyProjectionResolver";

    /** Constructor / field name for the projection-leaf registries lookup bean. */
    private static final String REGISTRIES_FIELD = "projectionLeafRegistries";

    /** Constructor / field name for the JPA entity manager. */
    private static final String ENTITY_MANAGER_FIELD = "onTheFlyProjectedEntityManager";

    /** Constructor / field name for the per-entity filter-spec builder bean. */
    private static final String SPEC_BUILDER_FIELD = "onTheFlyFilterSpecBuilder";

    /** Constructor / field name for the restricted-field registry consulted by the on-the-fly auth gate. */
    private static final String RESTRICTED_FIELD_REGISTRY_FIELD = "onTheFlyRestrictedFieldRegistry";

    /** Constructor / field name for the security-context accessor consulted by the on-the-fly auth gate. */
    private static final String SECURITY_CONTEXT_ACCESSOR_FIELD = "onTheFlySecurityContextAccessor";

    /**
     * The generated ownership bean's suffix, spelled out rather than shared with the stack module that emits
     * the bean, which depends on this one.
     */
    private static final String OWNERSHIP_SPEC_SUFFIX = "OwnershipSpec";

    /** Suffix appended to the entity simple name to derive the typed filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** Field-getter return template. */
    private static final String RETURN_FIELD = "return $N";

    /** Class-literal return template — used by the model-class and restricted-field-DTO-class getters. */
    private static final String RETURN_CLASS_LITERAL = "return $T.class";

    private OnTheFlyControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds the on-the-fly find-by-id and find-all (or filtered
     * find-all) superinterfaces to the generated controller.
     *
     * @param builder       the controller builder.
     * @param metadata      the entity metadata.
     * @param filterEnabled whether the entity carries
     *                      {@code @Queryable(filterable = true)}.
     */
    static void addSuperInterfaces(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final boolean filterEnabled) {

        // On-the-fly projection reads the entity directly (bypassing the
        // domain), so it binds the persistence id type — the embeddable for
        // a strongly-typed id, where the entity is Identifiable of the
        // wrapper rather than the flat wire-facing type.
        final TypeName boxedId = metadata.persistenceIdType();
        final ClassName entityType = metadata.entityTypeName();
        builder.addSuperinterface(
            ParameterizedTypeName.get(MVC_CONTROLLER_FIND_BY_ID_ON_THE_FLY_PROJECTED, boxedId, entityType));

        if (filterEnabled) {

            final ClassName typedFilterRequest
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
            builder.addSuperinterface(ParameterizedTypeName.get(MVC_CONTROLLER_FIND_ALL_FILTERED_ON_THE_FLY_PROJECTED,
                typedFilterRequest, boxedId, entityType));
        } else {

            builder.addSuperinterface(
                ParameterizedTypeName.get(MVC_CONTROLLER_FIND_ALL_ON_THE_FLY_PROJECTED, boxedId, entityType));
        }
    }

    private static boolean restrictedFieldAccessEnabled(final EntityMetadata metadata) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        return security.enabled() && security.fieldAccess();
    }

    /**
     * Emits the four (or five with the spec builder) getter
     * overrides matching the dependencies injected by
     * {@link #addDependencies(TypeSpec.Builder, MethodSpec.Builder, EntityMetadata, boolean)}.
     *
     * @param builder       the controller builder.
     * @param metadata      the entity metadata (used to type the
     *                      model-class getter return).
     * @param filterEnabled whether the entity carries
     *                      {@code @Queryable(filterable = true)}.
     */
    static
        void addAccessors(final TypeSpec.Builder builder, final EntityMetadata metadata, final boolean filterEnabled) {

        builder.addMethod(
            simpleFieldGetter("getOnTheFlyProjectionResolver", ON_THE_FLY_PROJECTION_RESOLVER, RESOLVER_FIELD));
        builder
            .addMethod(simpleFieldGetter("getProjectionLeafRegistries", PROJECTION_LEAF_REGISTRIES, REGISTRIES_FIELD));
        builder.addMethod(simpleFieldGetter("getOnTheFlyProjectedEntityManager", ENTITY_MANAGER, ENTITY_MANAGER_FIELD));
        builder.addMethod(buildModelClassGetter(metadata));

        if (filterEnabled) {

            final ParameterizedTypeName specBuilderType
                = ParameterizedTypeName.get(ON_THE_FLY_FILTER_SPEC_BUILDER, metadata.entityTypeName());
            builder.addMethod(MethodSpec.methodBuilder("getOnTheFlyFilterSpecBuilder")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(specBuilderType)
                .addStatement(RETURN_FIELD, SPEC_BUILDER_FIELD)
                .build());
        }

        if (metadata.owned()) {

            builder.addMethod(ownedRowScope(metadata));
        }

        if (restrictedFieldAccessEnabled(metadata)) {

            builder.addMethod(simpleFieldGetter("getOnTheFlyRestrictedFieldRegistry", RESTRICTED_FIELD_REGISTRY,
                RESTRICTED_FIELD_REGISTRY_FIELD));
            builder.addMethod(simpleFieldGetter("getOnTheFlySecurityContextAccessor",
                SpringClassNames.SECURITY_CONTEXT_ACCESSOR, SECURITY_CONTEXT_ACCESSOR_FIELD));
            builder.addMethod(buildRestrictedFieldDtoClassGetter(metadata));
        }
    }

    // The on-the-fly read queries the entity directly, past the service and the adapter that narrow every other read
    // of an owned entity, so the controller hands the support the entity's own read predicate to join to the query.
    private static MethodSpec ownedRowScope(final EntityMetadata metadata) {

        final ClassName ownership
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + OWNERSHIP_SPEC_SUFFIX);

        return MethodSpec.methodBuilder("getOnTheFlyRowScope")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, metadata.entityTypeName()))
            .addStatement("return $T.requireReadable()", ownership)
            .build();
    }

    private static MethodSpec buildRestrictedFieldDtoClassGetter(final EntityMetadata metadata) {

        final ClassName responseType = DomainTypes.responseOf(metadata);
        return MethodSpec.methodBuilder("getOnTheFlyRestrictedFieldDtoClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(CLASS_CLASS, WildcardTypeName.subtypeOf(Object.class)))
            .addStatement(RETURN_CLASS_LITERAL, responseType)
            .build();
    }

    private static MethodSpec buildModelClassGetter(final EntityMetadata metadata) {

        final ClassName entityType = metadata.entityTypeName();
        return MethodSpec.methodBuilder("getOnTheFlyProjectedModelClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(CLASS_CLASS, entityType))
            .addStatement(RETURN_CLASS_LITERAL, entityType)
            .build();
    }

    private static
        MethodSpec simpleFieldGetter(final String methodName, final ClassName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, fieldName)
            .build();
    }
}
