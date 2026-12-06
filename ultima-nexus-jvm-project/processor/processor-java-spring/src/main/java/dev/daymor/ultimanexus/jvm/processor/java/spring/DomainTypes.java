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
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Static helpers for resolving the application-layer domain
 * {@link ClassName} and the HTTP body-shape types from
 * {@link EntityMetadata}.
 *
 * <p>
 * Generators in this module call
 * {@link #domainOf(EntityMetadata)} at every service-layer boundary
 * that speaks to the application layer (Service, internal Adaptable
 * pipelines, PATCH dispatch). At the HTTP boundary they call
 * {@link #requestOf(EntityMetadata)} and {@link #responseOf(EntityMetadata)}
 * instead, so the generated controller binds its inbound and outbound
 * type parameters to the user-declared request / response records.
 * In {@code SAME} (NONE) and {@code SINGLE} typologies the request,
 * response, and domain all resolve to the same type; in {@code SPLIT}
 * they diverge.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class DomainTypes {

    /** Class-name suffix of the composed port interface the service injects, in every topology. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Class-name suffix of the backend persistence-adapter bean that implements the port interface. */
    private static final String PERSISTENCE_ADAPTER_SUFFIX = "PersistenceAdapter";

    /** Class-name suffix of the generated typed filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** Class-name suffix of the generated typed aggregate-request record. */
    private static final String AGGREGATE_REQUEST_SUFFIX = "AggregateRequest";

    private DomainTypes() {

        // Not instantiable
    }

    /**
     * Returns the generated typed {@code {Entity}FilterRequest} record type.
     *
     * @param  metadata the entity metadata
     * @return          the filter-request {@link ClassName}
     */
    public static ClassName filterRequestOf(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
    }

    /**
     * Returns the generated typed {@code {Entity}AggregateRequest} record
     * type.
     *
     * @param  metadata the entity metadata
     * @return          the aggregate-request {@link ClassName}
     */
    public static ClassName aggregateRequestOf(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + AGGREGATE_REQUEST_SUFFIX);
    }

    /**
     * Returns the simple name of the composed {@code {Entity}OutputPort} port
     * interface — the hexagonal contract the generated service injects, and
     * the type every backend persistence adapter implements. The name is
     * uniform across topologies: {@code {Entity}OutputPort} in {@code NONE}
     * (SAME), {@code SINGLE}, and {@code SPLIT} mode alike. When the framework
     * annotation sits on a user-supplied custom base type, that interface is
     * itself named {@code {Entity}OutputPort} and already extends the
     * framework output ports, so it is the injected type too. Every backend
     * generator (JPA / jOOQ / R2DBC / HTTP / messaging / AI) emits an adapter
     * of the matching {@code {Entity}PersistenceAdapter} name implementing
     * this interface, so the service wires any backend interchangeably.
     *
     * @param  metadata the entity metadata
     * @return          the composed port-interface simple name
     */
    public static String writeOutputPortSimpleName(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + OUTPUT_PORT_SUFFIX;
    }

    /**
     * Returns the simple name of the backend persistence-adapter
     * {@code @Component} that implements the composed
     * {@code {Entity}OutputPort} port interface: {@code {Entity}PersistenceAdapter},
     * uniform across every backend (JPA / jOOQ / R2DBC / HTTP / messaging /
     * AI). This is the concrete bean; {@link #writeOutputPortSimpleName} is the
     * interface the service injects.
     *
     * @param  metadata the entity metadata
     * @return          the backend adapter bean simple name
     */
    public static String persistenceAdapterSimpleName(final EntityMetadata metadata) {

        return persistenceAdapterSimpleName(metadata, "");
    }

    /**
     * Returns the persistence-adapter bean simple name for a specific CQRS
     * slice: {@code {Entity}ReadPersistenceAdapter} /
     * {@code {Entity}WritePersistenceAdapter} for the {@code "Read"} /
     * {@code "Write"} discriminator, or {@code {Entity}PersistenceAdapter} for
     * the empty discriminator (the single unified adapter).
     *
     * @param  metadata      the entity metadata
     * @param  discriminator the CQRS discriminator ({@code "Read"},
     *                       {@code "Write"}, or {@code ""})
     * @return               the backend adapter bean simple name for the slice
     */
    public static String persistenceAdapterSimpleName(final EntityMetadata metadata, final String discriminator) {

        return metadata.entitySimpleName() + discriminator + PERSISTENCE_ADAPTER_SUFFIX;
    }

    /**
     * Returns the application-layer domain type for the given
     * entity metadata, or the entity type itself when the
     * typology is {@code SAME} or the store is reactive.
     *
     * <p>
     * The reactive stack carries one type end to end — its service,
     * ports and controller all bind the entity, and the generated
     * controller's body mappers are identities — so it has no separate
     * domain type to resolve, whatever DTO typology the entity declares.
     * </p>
     *
     * <p>
     * Which entities those are is answered by the adapter plan rather than
     * derived here, so this and the accessor chooser cannot give different
     * answers to the same question.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          the domain {@link ClassName}
     */
    public static ClassName domainOf(final EntityMetadata metadata) {

        if (metadata.adapterPlan().carriesGeneratedEntityEndToEnd()) {

            return metadata.entityTypeName();
        }
        return metadata.naming().dtoTypology().domainTypeOr(metadata.entityTypeName());
    }

    /**
     * Returns the inbound HTTP request body type for the given
     * entity metadata. In {@code SAME} mode this is the entity;
     * in {@code SINGLE} it is the unified DTO; in {@code SPLIT}
     * it is the dedicated {@code *Request} record.
     *
     * @param  metadata the entity metadata
     * @return          the request body {@link ClassName}
     */
    public static ClassName requestOf(final EntityMetadata metadata) {

        return metadata.bodyTypes().request();
    }

    /**
     * Returns the outbound HTTP response body type for the given
     * entity metadata. In {@code SAME} mode this is the entity;
     * in {@code SINGLE} it is the unified DTO; in {@code SPLIT}
     * it is the dedicated {@code *Response} record.
     *
     * @param  metadata the entity metadata
     * @return          the response body {@link ClassName}
     */
    public static ClassName responseOf(final EntityMetadata metadata) {

        return metadata.bodyTypes().response();
    }

    /**
     * Returns the typed PATCH-request body type for the given
     * entity metadata, or {@code null} when no dedicated
     * {@code *PatchRequest} record was generated (NONE typology
     * keeps the entity as the PATCH shape — return that instead).
     *
     * @param  metadata the entity metadata
     * @return          the patch-request {@link ClassName}, never
     *                  {@code null} (falls back to the request type
     *                  when no dedicated patch-request was generated)
     */
    public static ClassName patchRequestOf(final EntityMetadata metadata) {

        final @Nullable ClassName patchRequest = metadata.bodyTypes().patchRequest();

        if (patchRequest != null) {

            return patchRequest;
        }
        return requestOf(metadata);
    }

    /**
     * Returns the source expression that yields the wire response
     * body from an in-scope domain variable: the variable itself in
     * {@code SAME} mode (the domain is the wire shape), or
     * {@code <dtoMapperField>.toX(<domainVar>)} in {@code SINGLE} /
     * {@code SPLIT} mode where the generated DTO mapper converts the
     * domain to its response record.
     *
     * @param  metadata       the entity metadata
     * @param  dtoMapperField the injected DTO-mapper field name
     * @param  domainVar      the in-scope domain variable name
     * @return                the response-body source expression
     */
    public static
        String responseBodyExpr(final EntityMetadata metadata, final String dtoMapperField, final String domainVar) {

        final String mapper = metadata.naming().dtoTypology().responseMapperMethod();

        if (mapper.isEmpty()) {

            return domainVar;
        }
        return dtoMapperField + "." + mapper + "(" + domainVar + ")";
    }

    /**
     * Returns the name of the method reading a field off a model of the given
     * type: the component accessor when the type is the author's own record,
     * a bean getter for a generated class.
     *
     * <p>
     * Decided by the type actually read rather than by the source kind alone,
     * because a record whose stack generates a separate model class is read as
     * that class.
     * </p>
     *
     * {@snippet :
     *
     * String accessor = DomainTypes.readAccessor(metadata, DomainTypes.domainOf(metadata), "title", titleType);
     * // "title" for a record domain, "getTitle" for a generated class
     * }
     *
     * @param  metadata  the entity metadata.
     * @param  modelType the type the field is read from.
     * @param  fieldName the field.
     * @param  fieldType the field's type, which decides a boolean getter's prefix.
     * @return           the accessor method name.
     */
    public static String readAccessor(
        final EntityMetadata metadata, final ClassName modelType, final String fieldName, final TypeName fieldType) {

        if (metadata.sourceKind() == SourceKind.RECORD && modelType.equals(metadata.sourceTypeName())) {

            return fieldName;
        }
        return GetterNames.toGetterName(fieldName, fieldType);
    }
}
