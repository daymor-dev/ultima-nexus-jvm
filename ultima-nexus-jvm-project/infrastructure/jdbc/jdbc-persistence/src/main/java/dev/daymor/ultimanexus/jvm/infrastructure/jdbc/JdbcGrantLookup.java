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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;

/**
 * Finds the rows other subjects granted a subject read access to, by reading the grant entity's own table through
 * Spring Data JDBC.
 *
 * <p>
 * The blocking peer of the R2DBC grant lookup. The grant entity is addressed through the persistence layer's
 * mapping, so table and column names are whatever the application's naming strategy makes of the properties the
 * grant declares. The grant rows are read directly rather than through the grant entity's generated adapter: that
 * adapter narrows every read to the caller's own rows, and the question asked here is about rows the caller does
 * not own.
 * </p>
 *
 * <p>
 * A subject with no grant gets an empty result, never an error, and a grant row whose target is {@code null}
 * opens nothing.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipGrantLookup lookup = new JdbcGrantLookup(operations, Set.of("com.acme.persistence.ShareEntity"));
 *
 * List<Object> opened = lookup.grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipGrantLookup
 * @since  0.9.0
 */
public final class JdbcGrantLookup implements OwnershipGrantLookup {

    /** The grant argument's name, for the null checks every entry point shares. */
    private static final String GRANT_ARG = "grant";

    /** The identifier property every generated JDBC entity maps. */
    private static final String ID_PROPERTY = "id";

    /** Stands for a grant row with no issuer, which never equals an owner. */
    private static final Object NO_ISSUER = new Object();

    /** The blocking Spring Data JDBC entry point the grant rows are read with. */
    private final JdbcAggregateOperations operations;

    /** The persistence types of the grant entities this lookup answers for. */
    private final Set<String> entityTypes;

    /**
     * Creates a lookup over the grant entities of one application.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param grantEntityTypes    the fully qualified persistence types of the grant entities it answers for.
     */
    public JdbcGrantLookup(final JdbcAggregateOperations aggregateOperations, final Set<String> grantEntityTypes) {

        this.operations = Objects.requireNonNull(aggregateOperations, "aggregateOperations");
        this.entityTypes = Set.copyOf(Objects.requireNonNull(grantEntityTypes, "grantEntityTypes"));
    }

    @Override
    public boolean supports(final ReadGrant grant) {

        return entityTypes.contains(Objects.requireNonNull(grant, GRANT_ARG).entityType());
    }

    @Override
    public List<Object> grantedTargets(final ReadGrant grant, final Object subject) {

        Objects.requireNonNull(grant, GRANT_ARG);
        Objects.requireNonNull(subject, "subject");
        final Class<?> type = entityType(grant.entityType());
        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(type);
        final RelationalPersistentProperty target = mapped.getRequiredPersistentProperty(grant.targetProperty());
        final Map<Object, Set<Object>> issuers = new LinkedHashMap<>();

        for (final Object row: operations.findAll(Query.query(criteria(mapped, grant, subject)), type)) {

            final Object id = identifier(mapped.getPropertyAccessor(row).getProperty(target));

            if (id != null) {

                issuers.computeIfAbsent(id, JdbcGrantLookup::newSet).add(issuerOf(mapped, grant, row));
            }
        }

        if (!grant.verifiesIssuer() || issuers.isEmpty()) {

            return new ArrayList<>(issuers.keySet());
        }
        return retainIssuedByOwner(grant, issuers);
    }

    @Override
    public List<OwnershipPreviewRow> targetFields(final ReadGrant grant, final List<Object> ids) {

        Objects.requireNonNull(grant, GRANT_ARG);

        if (ids.isEmpty()) {

            return List.of();
        }
        final Class<?> type = entityType(grant.targetType());
        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(type);
        final List<RelationalPersistentProperty> fields = new ArrayList<>();

        for (final String field: grant.previewFields()) {

            fields.add(mapped.getRequiredPersistentProperty(field));
        }
        final List<OwnershipPreviewRow> rows = new ArrayList<>();

        for (final Object row: operations.findAll(Query.query(Criteria.where(ID_PROPERTY).in(ids)), type)) {

            rows.add(previewRow(mapped, fields, row));
        }
        return rows;
    }

    private static OwnershipPreviewRow previewRow(
        final RelationalPersistentEntity<?> mapped, final List<RelationalPersistentProperty> fields, final Object row) {

        final List<@Nullable Object> values = new ArrayList<>();

        for (final RelationalPersistentProperty field: fields) {

            values.add(mapped.getPropertyAccessor(row).getProperty(field));
        }
        return new OwnershipPreviewRow(mapped.getIdentifierAccessor(row).getRequiredIdentifier(), values);
    }

    // A grant counts only when its issuer, the grant row's own owner, is the owner of the row it opens: a share
    // forged by anybody else opens nothing.
    private List<Object> retainIssuedByOwner(final ReadGrant grant, final Map<Object, Set<Object>> issuers) {

        final Class<?> type = entityType(grant.targetType());
        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(type);
        final RelationalPersistentProperty owner = mapped.getRequiredPersistentProperty(grant.targetOwner());
        final List<Object> retained = new ArrayList<>();
        final Query owned = Query.query(Criteria.where(ID_PROPERTY).in(new ArrayList<>(issuers.keySet())));

        for (final Object row: operations.findAll(owned, type)) {

            final Object id = mapped.getIdentifierAccessor(row).getIdentifier();
            final Object ownedBy = identifier(mapped.getPropertyAccessor(row).getProperty(owner));

            if (id != null && ownedBy != null && issuers.getOrDefault(id, Set.of()).contains(ownedBy)) {

                retained.add(id);
            }
        }
        return retained;
    }

    private static Set<Object> newSet(final Object ignored) {

        return new LinkedHashSet<>();
    }

    private Object issuerOf(final RelationalPersistentEntity<?> mapped, final ReadGrant grant, final Object row) {

        if (!grant.verifiesIssuer()) {

            return NO_ISSUER;
        }
        final Object issuer = identifier(
            mapped.getPropertyAccessor(row).getProperty(mapped.getRequiredPersistentProperty(grant.issuerProperty())));

        if (issuer == null) {

            return NO_ISSUER;
        }
        return issuer;
    }

    // A reference to another aggregate is held as its identifier; the mapping context also resolves a reference
    // held as the entity itself.
    private @Nullable Object identifier(final @Nullable Object reference) {

        if (reference instanceof AggregateReference<?, ?> aggregate) {

            return aggregate.getId();
        }

        if (reference == null
            || reference instanceof CharSequence
            || reference instanceof Number
            || reference instanceof UUID
            || reference instanceof Enum<?>) {

            return reference;
        }
        return operations.getConverter()
            .getMappingContext()
            .getRequiredPersistentEntity(reference.getClass())
            .getIdentifierAccessor(reference)
            .getIdentifier();
    }

    private static
        Criteria criteria(final RelationalPersistentEntity<?> mapped, final ReadGrant grant, final Object subject) {

        final Criteria forSubject = Criteria.where(grant.subjectProperty()).is(subject);

        if (!grant.conditional()) {

            return forSubject;
        }
        final Class<?> conditionType = mapped.getRequiredPersistentProperty(grant.whenProperty()).getType();
        final List<Object> values = new ArrayList<>();

        for (final String value: grant.whenValues()) {

            values.add(conditionValue(conditionType, value));
        }
        return forSubject.and(grant.whenProperty()).in(values);
    }

    // A status enum is stored by name; handing the mapping the constant, not the text, keeps the value converted
    // the way every other write of that column is.
    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private static Object conditionValue(final Class<?> conditionType, final String value) {

        if (conditionType.isEnum()) {

            return Enum.valueOf((Class<? extends Enum>) conditionType, value);
        }
        return value;
    }

    private static Class<?> entityType(final String name) {

        try {

            return ClassUtils.forName(name, null);
        } catch (final ClassNotFoundException | LinkageError failure) {

            throw new IllegalStateException(
                "The read grant names the persistence type " + name + ", which is not on the classpath", failure);
        }
    }
}
