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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationship;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The relationships a generated relational output adapter resolves a filter path through, and the code that wires
 * them into its query executor.
 *
 * <p>
 * A relational store reads one table per query, so a filter such as {@code company.name} is answered by looking the
 * related rows up first and filtering on the foreign key or identifier the adapter's own row holds (see
 * {@code RelationshipFilters}). This is the generation side: it names, from the entity's relationships and the
 * inverse paths other entities contribute, how each path starts — a to-one foreign key, a join table, or the related
 * rows' own key — and which related entity's output port answers the lookup. The port is taken through an
 * {@code ObjectProvider}, so two entities relating to each other do not need each other to be constructed first.
 * </p>
 *
 * <p>
 * A related entity that serves no filtered read has no port to ask, so it is left out, and {@link BackendFilterShapes}
 * offers no path through it.
 * </p>
 *
 * {@snippet :
 *
 * RelationalRelationships relationships
 *     = RelationalRelationships.of(metadata, queryConfig, environment, RelationalRelationships.Backend.JDBC);
 *
 * CodeBlock registry = relationships.registry();
 * }
 *
 * @author Malcolm Rozé
 * @see    BackendFilterShapes
 * @since  0.9.0
 */
final class RelationalRelationships {

    /** The registry the generated adapter builds. */
    static final ClassName RELATIONSHIP_FILTERS
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.filter", "RelationshipFilters");

    /** The related-row lookup of a blocking store. */
    static final ClassName PORT_RELATED_ROWS
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.port.output.filter", "PortRelatedRows");

    /** The related-row lookup of the reactive store. */
    static final ClassName R2DBC_RELATED_ROWS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcRelationships", "RelatedRows");

    /** The join table's description. */
    private static final ClassName LINK = RELATIONSHIP_FILTERS.nestedClass("Link");

    /** The type of the lazily resolved related port. */
    private static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** The suffix of every generated output port. */
    private static final String PORT_SUFFIX = "OutputPort";

    /** The suffix of the provider parameter. */
    private static final String PROVIDER_SUFFIX = "Provider";

    /** The suffix of every foreign-key and join-table key column. */
    private static final String KEY_SUFFIX = "_id";

    /** No relationship: the adapter resolves nothing. */
    private static final RelationalRelationships UNRELATED = new RelationalRelationships(List.of());

    /** The registrations, in declaration order. */
    private final List<Registration> registered;

    private RelationalRelationships(final List<Registration> found) {

        this.registered = List.copyOf(found);
    }

    /**
     * Returns the resolution of an entity that reaches through no relationship.
     *
     * @return the empty resolution.
     */
    static RelationalRelationships none() {

        return UNRELATED;
    }

    /**
     * Resolves the relationships of an entity whose filter paths may start at them.
     *
     * @param  metadata    the entity.
     * @param  queryConfig the resolved query configuration, whose inverses add paths starting at other entities.
     * @param  backend     the relational store the entity is kept in.
     * @return             the resolution.
     */
    static RelationalRelationships of(
        final EntityMetadata metadata, final QueryConfig queryConfig, final Backend backend) {

        if (!queryConfig.filterEnabled()) {

            return UNRELATED;
        }
        final Map<String, Registration> found = new LinkedHashMap<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && property.relationship().mapping().targetFilterable()) {

                register(found, declared(metadata, property, backend));
            }
        }

        for (final SourceInverseRelationship inverse: queryConfig.inverses()) {

            final SourceType owner = inverse.ownerSource();

            if (inverse.ownerFilterable()) {

                register(found, inverse(inverse, owner));
            }
        }
        return new RelationalRelationships(new ArrayList<>(found.values()));
    }

    /**
     * Returns whether any relationship is registered.
     *
     * @return {@code true} when the adapter resolves at least one path.
     */
    boolean isEmpty() {

        return registered.isEmpty();
    }

    /**
     * Returns the registrations.
     *
     * @return the registrations, in declaration order.
     */
    List<Registration> registrations() {

        return registered;
    }

    /**
     * Adds the lazily resolved port of every related entity to the constructor.
     *
     * @param constructor the adapter's constructor.
     */
    void addProviders(final MethodSpec.Builder constructor) {

        for (final ClassName port: ports()) {

            constructor.addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(OBJECT_PROVIDER, port), providerName(port), Modifier.FINAL)
                .build());
        }
    }

    /**
     * Returns the expression building the registry.
     *
     * @return {@code RelationshipFilters.builder()....build()}.
     */
    CodeBlock registry() {

        final CodeBlock.Builder code = CodeBlock.builder().add("$T.builder()", RELATIONSHIP_FILTERS);

        for (final Registration registration: registered) {

            switch (registration.kind()) {

                case TO_ONE -> code.add(".toOne($S)", registration.name());
                case JOIN_TABLE -> code.add(".joinTable($S, new $T($S, $S, $S))", registration.name(), LINK,
                    registration.table(), registration.ownerColumn(), registration.targetColumn());
                case INVERSE_KEY -> code.add(".inverseKey($S, $S, $S)", registration.name(), registration.table(),
                    registration.ownerColumn());
                default -> throw new IllegalStateException(registration.kind().name());
            }
        }
        return code.add(".build()").build();
    }

    /**
     * Returns the expression naming, for every registered relationship, the lookup of its related rows.
     *
     * @param  lookup the related-row factory a store provides, for example {@code PortRelatedRows}.
     * @return        {@code Map.ofEntries(Map.entry("company", lookup.of(() -> provider.getObject())), ...)}.
     */
    CodeBlock relatedRows(final ClassName lookup) {

        final List<CodeBlock> entries = new ArrayList<>(registered.size());

        for (final Registration registration: registered) {

            entries.add(CodeBlock.of("$T.entry($S, $T.of(() -> $N.getObject()))", Map.class, registration.name(),
                lookup, providerName(registration.port())));
        }
        return CodeBlock.of("$T.ofEntries($L)", Map.class, CodeBlock.join(entries, ", "));
    }

    /**
     * Returns the name a related port's provider parameter has.
     *
     * @param  port the related entity's output port.
     * @return      the parameter name.
     */
    String providerName(final ClassName port) {

        return NamingConventions.decapitalize(port.simpleName()) + PROVIDER_SUFFIX;
    }

    private List<ClassName> ports() {

        return registered.stream().map(Registration::port).distinct().toList();
    }

    private static void register(final Map<String, Registration> found, final @Nullable Registration registration) {

        if (registration != null) {

            found.putIfAbsent(registration.name(), registration);
        }
    }

    private static
        Registration declared(final EntityMetadata metadata, final PropertyDescriptor property, final Backend backend) {

        final RelationshipDescriptor relationship = property.relationship();
        final String owner = NamingConventions.toSnakeCase(metadata.entitySimpleName());
        final String target = NamingConventions.toSnakeCase(relationship.targetSourceType().simpleName());
        final ClassName port = portOf(relationship.targetSourceType());
        final String name = property.fieldName();
        final boolean owning = relationship.mappedBy().isEmpty();

        if (relationship.isToOne() && owning) {

            return new Registration(name, Kind.TO_ONE, "", "", "", port);
        }

        if (relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

            final String table;

            if (owning) {

                table = owner + '_' + target;
            } else {

                table = target + '_' + owner;
            }
            return new Registration(name, Kind.JOIN_TABLE, table, owner + KEY_SUFFIX, target + KEY_SUFFIX, port);
        }
        return new Registration(name, Kind.INVERSE_KEY, target, childKey(relationship, backend), "", port);
    }

    // Spring Data JDBC writes an owned child collection through the back-reference column its entity maps; the other
    // stores read the child's own to-one named by mappedBy.
    private static String childKey(final RelationshipDescriptor relationship, final Backend backend) {

        final boolean mappedByNamed = backend != Backend.JDBC && !relationship.mappedBy().isEmpty();
        final boolean noJoinColumn = relationship.joinColumn().isEmpty();
        final String key;

        if (mappedByNamed) {

            key = ForeignKeyColumns.of(relationship.mappedBy(), "");
        } else if (noJoinColumn) {

            key = ForeignKeyColumns.of(relationship.inverseFieldName(), "");
        } else {

            key = relationship.joinColumn();
        }
        return key;
    }

    private static Registration inverse(final SourceInverseRelationship inverse, final SourceType owner) {

        return new Registration(inverse.inversePathName(), Kind.INVERSE_KEY,
            NamingConventions.toSnakeCase(owner.className().simpleName()),
            ForeignKeyColumns.of(inverse.ownerFieldName(), ""), "", portOf(owner.className()));
    }

    private static ClassName portOf(final ClassName entity) {

        return ClassName.get(entity.packageName(), entity.simpleName() + PORT_SUFFIX);
    }

    /** How an owner row reaches its related rows. */
    enum Kind {

        /** The owner row holds the related row's identifier as a foreign key. */
        TO_ONE,

        /** A join table holds one row per owner and related row. */
        JOIN_TABLE,

        /** The related rows hold the owner's identifier as a foreign key. */
        INVERSE_KEY
    }

    /** The relational store an entity is kept in. */
    enum Backend {

        /** Spring Data JDBC. */
        JDBC,

        /** jOOQ. */
        JOOQ,

        /** Spring Data R2DBC. */
        R2DBC
    }

    /**
     * One relationship a filter path may start at.
     *
     * @param name         the name a filter path starts with.
     * @param kind         how the owner reaches the related rows.
     * @param table        the join table or the related rows' table; empty for a to-one.
     * @param ownerColumn  the column naming the owner; empty for a to-one.
     * @param targetColumn the join table's column naming the related row; empty otherwise.
     * @param port         the related entity's output port.
     */
    record Registration(
        String name, Kind kind, String table, String ownerColumn, String targetColumn, ClassName port) {}
}
