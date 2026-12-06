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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;

import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;

/**
 * Finds the rows other subjects granted a subject read access to, by querying the grant entity through JPA.
 *
 * <p>
 * The grant entity is queried with its own attributes, so table and column names are whatever the persistence
 * mapping makes of them. The grant rows are read directly rather than through the grant entity's generated
 * adapter: that adapter narrows every read to the caller's own rows, and the question asked here is about rows
 * the caller does not own.
 * </p>
 *
 * <p>
 * A subject with no grant gets an empty result, never an error, and a grant row whose target is {@code null}
 * opens nothing.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipGrantLookup lookup = new JpaGrantLookup(entityManager, Set.of("com.acme.persistence.ShareEntity"));
 *
 * List<Object> opened = lookup.grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipGrantLookup
 * @since  0.9.0
 */
public final class JpaGrantLookup implements OwnershipGrantLookup {

    /** The grant argument's name. */
    private static final String GRANT_ARG = "grant";

    /** The identifier attribute every generated entity declares. */
    private static final String ID_ATTRIBUTE = "id";

    /** Stands for a grant row that is not verified against an owner. */
    private static final String NO_ISSUER_MARK = "unverified";

    /** The entity manager the grant rows are read with. */
    private final EntityManager entityManager;

    /** The persistence types of the grant entities this lookup answers for. */
    private final Set<String> entityTypes;

    /**
     * Creates a lookup over the grant entities of one application.
     *
     * @param manager          the entity manager, a shared proxy bound to the current transaction.
     * @param grantEntityTypes the fully qualified persistence types of the grant entities it answers for.
     */
    public JpaGrantLookup(final EntityManager manager, final Set<String> grantEntityTypes) {

        this.entityManager = Objects.requireNonNull(manager, "manager");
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
        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Object[]> query = builder.createQuery(Object[].class);
        final Root<?> root = query.from(entityType(grant.entityType()));
        final Path<Object> target = root.get(grant.targetProperty()).get(ID_ATTRIBUTE);
        final List<Predicate> where = new ArrayList<>();

        where.add(builder.equal(root.get(grant.subjectProperty()), subject));
        where.add(target.isNotNull());

        if (grant.conditional()) {

            final Path<Object> condition = root.get(grant.whenProperty());

            where.add(condition.in(conditionValues(condition.getJavaType(), grant.whenValues())));
        }
        query.select(builder.array(target, issuerSelection(root, grant))).where(where.toArray(Predicate[]::new));
        final Map<Object, Set<Object>> issuers = new LinkedHashMap<>();

        for (final Object[] row: entityManager.createQuery(query).getResultList()) {

            issuers.computeIfAbsent(row[0], JpaGrantLookup::newSet).add(identity(row[1]));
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
        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Object[]> query = builder.createQuery(Object[].class);
        final Root<?> root = query.from(entityType(grant.targetType()));
        final List<Selection<?>> selections = new ArrayList<>();
        selections.add(root.get(ID_ATTRIBUTE));

        for (final String field: grant.previewFields()) {

            selections.add(root.get(field));
        }
        query.select(builder.array(selections.toArray(Selection<?>[]::new))).where(root.get(ID_ATTRIBUTE).in(ids));
        final List<OwnershipPreviewRow> rows = new ArrayList<>();

        for (final Object[] row: entityManager.createQuery(query).getResultList()) {

            rows.add(new OwnershipPreviewRow(row[0], Arrays.asList(row).subList(1, row.length)));
        }
        return rows;
    }

    // The issuer is selected as the attribute itself; a related entity is compared by its identifier below.
    private Selection<?> issuerSelection(final Root<?> root, final ReadGrant grant) {

        if (!grant.verifiesIssuer()) {

            return entityManager.getCriteriaBuilder().literal(NO_ISSUER_MARK);
        }
        return root.get(grant.issuerProperty());
    }

    // A grant counts only when its issuer, the grant row's own owner, is the owner of the row it opens: a share
    // forged by anybody else opens nothing.
    private List<Object> retainIssuedByOwner(final ReadGrant grant, final Map<Object, Set<Object>> issuers) {

        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Object[]> query = builder.createQuery(Object[].class);
        final Root<?> root = query.from(entityType(grant.targetType()));

        query.select(builder.array(root.get(ID_ATTRIBUTE), root.get(grant.targetOwner())))
            .where(root.get(ID_ATTRIBUTE).in(issuers.keySet()));
        final List<Object> retained = new ArrayList<>();

        for (final Object[] row: entityManager.createQuery(query).getResultList()) {

            final Object owner = identity(row[1]);

            if (owner != null && issuers.getOrDefault(row[0], Set.of()).contains(owner)) {

                retained.add(row[0]);
            }
        }
        return retained;
    }

    private static Set<Object> newSet(final Object ignored) {

        return new LinkedHashSet<>();
    }

    // A related entity is compared by its identifier, a scalar by itself.
    private Object identity(final Object value) {

        if (value == null
            || value instanceof CharSequence
            || value instanceof Number
            || value instanceof UUID
            || value instanceof Enum<?>) {

            return value;
        }

        try {

            return entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(value);
        } catch (final IllegalArgumentException notAnEntity) {

            return value;
        }
    }

    // A status enum is stored by name; handing the query the constant, not the text, keeps the value converted
    // the way every other write of that column is.
    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private static List<Object> conditionValues(final Class<?> conditionType, final List<String> values) {

        final List<Object> converted = new ArrayList<>(values.size());

        for (final String value: values) {

            if (conditionType.isEnum()) {

                converted.add(Enum.valueOf((Class<? extends Enum>) conditionType, value));
            } else {

                converted.add(value);
            }
        }
        return converted;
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
