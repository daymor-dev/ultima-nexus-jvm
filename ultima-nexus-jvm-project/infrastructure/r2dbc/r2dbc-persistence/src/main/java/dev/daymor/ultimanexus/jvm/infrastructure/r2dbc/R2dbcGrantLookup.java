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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.util.ClassUtils;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactivePreviewLookup;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Finds the rows other subjects granted a subject read access to, by reading
 * the grant entity's own table.
 *
 * <p>
 * The grant entity is addressed through the persistence layer's mapping, so
 * table and column names are whatever the application's naming strategy makes
 * of the properties the grant declares. The grant rows are read directly rather
 * than through the grant entity's generated adapter: that adapter narrows every
 * read to the caller's own rows, and the question asked here is about rows the
 * caller does not own.
 * </p>
 *
 * <p>
 * A subject with no grant gets an empty result, never an error, and a grant row
 * whose target is {@code null} opens nothing.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Object> playlists = new R2dbcGrantLookup(() -> template).grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveGrantLookup
 * @since  0.9.0
 */
public final class R2dbcGrantLookup implements ReactiveGrantLookup, ReactivePreviewLookup {

    /** The grant argument's name, for the null checks every entry point shares. */
    private static final String GRANT_ARG = "grant";

    /** Stands for an owned row with no owner, which no grant issuer equals. */
    private static final Object NO_OWNER = new Object();

    /** Supplies the template, resolved on first use so the lookup can be registered before it exists. */
    private final Supplier<R2dbcEntityTemplate> template;

    /**
     * Creates a lookup over the template the supplier answers.
     *
     * @param entityTemplate supplies the template the grant rows are read with.
     */
    public R2dbcGrantLookup(final Supplier<R2dbcEntityTemplate> entityTemplate) {

        this.template = Objects.requireNonNull(entityTemplate, "entityTemplate");
    }

    @Override
    public Flow.Publisher<Object> grantedTargets(final ReadGrant grant, final Object subject) {

        Objects.requireNonNull(grant, GRANT_ARG);
        Objects.requireNonNull(subject, "subject");

        return ReactorFlow.toFlow(Flux.defer(() -> select(grant, subject)));
    }

    @Override
    public Flow.Publisher<OwnershipPreviewRow> targetFields(final ReadGrant grant, final List<Object> ids) {

        Objects.requireNonNull(grant, GRANT_ARG);

        if (ids.isEmpty()) {

            return ReactorFlow.toFlow(Flux.empty());
        }
        return ReactorFlow.toFlow(Flux.defer(() -> previews(grant, ids)));
    }

    private Flux<OwnershipPreviewRow> previews(final ReadGrant grant, final List<Object> ids) {

        final R2dbcEntityTemplate entityTemplate = template.get();
        final Class<?> type = entityType(grant.targetType());
        final RelationalPersistentEntity<?> mapped
            = entityTemplate.getConverter().getMappingContext().getRequiredPersistentEntity(type);
        final List<RelationalPersistentProperty> fields = new ArrayList<>();

        for (final String field: grant.previewFields()) {

            fields.add(mapped.getRequiredPersistentProperty(field));
        }
        final Criteria opened = Criteria.where(mapped.getRequiredIdProperty().getName()).in(ids);

        return entityTemplate.select(Query.query(opened), type).map(row -> previewRow(mapped, fields, row));
    }

    private static OwnershipPreviewRow previewRow(
        final RelationalPersistentEntity<?> mapped, final List<RelationalPersistentProperty> fields, final Object row) {

        final List<@Nullable Object> values = new ArrayList<>();

        for (final RelationalPersistentProperty field: fields) {

            values.add(mapped.getPropertyAccessor(row).getProperty(field));
        }
        return new OwnershipPreviewRow(mapped.getIdentifierAccessor(row).getRequiredIdentifier(), values);
    }

    private Flux<Object> select(final ReadGrant grant, final Object subject) {

        final R2dbcEntityTemplate entityTemplate = template.get();
        final Class<?> type = entityType(grant.entityType());
        final RelationalPersistentEntity<?> mapped
            = entityTemplate.getConverter().getMappingContext().getRequiredPersistentEntity(type);
        final RelationalPersistentProperty target = mapped.getRequiredPersistentProperty(grant.targetProperty());

        return entityTemplate.select(Query.query(criteria(mapped, grant, subject)), type)
            .flatMap(row -> issued(mapped, grant, target, row))
            .collectList()
            .flatMapMany(rows -> verified(entityTemplate, grant, rows));
    }

    private static Flux<Issued> issued(
        final RelationalPersistentEntity<?> mapped, final ReadGrant grant, final RelationalPersistentProperty target,
        final Object row) {

        final Object id = mapped.getPropertyAccessor(row).getProperty(target);

        if (id == null) {

            return Flux.empty();
        }
        Object issuer = null;

        if (grant.verifiesIssuer()) {

            issuer = mapped.getPropertyAccessor(row)
                .getProperty(mapped.getRequiredPersistentProperty(grant.issuerProperty()));
        }
        return Flux.just(new Issued(id, issuer));
    }

    // A grant row counts only when whoever wrote it owns the row it opens. The grant is created through the
    // generated surface by the owner alone, but a row written any other way (an old release, a script, an
    // insert) carries no such guarantee, and honouring it would let one subject open another's rows.
    private Flux<Object> verified(
        final R2dbcEntityTemplate entityTemplate, final ReadGrant grant, final List<Issued> rows) {

        if (!grant.verifiesIssuer()) {

            return Flux.fromIterable(rows).map(Issued::target);
        }

        if (rows.isEmpty()) {

            return Flux.empty();
        }
        final Class<?> ownedType = entityType(grant.targetType());
        final RelationalPersistentEntity<?> owned
            = entityTemplate.getConverter().getMappingContext().getRequiredPersistentEntity(ownedType);
        final RelationalPersistentProperty ownerProperty = owned.getRequiredPersistentProperty(grant.targetOwner());
        final List<Object> ids = rows.stream().map(Issued::target).distinct().toList();

        return entityTemplate
            .select(Query.query(Criteria.where(owned.getRequiredIdProperty().getName()).in(ids)), ownedType)
            .collectMap(row -> owned.getIdentifierAccessor(row).getRequiredIdentifier(),
                row -> Objects.requireNonNullElse(owned.getPropertyAccessor(row).getProperty(ownerProperty), NO_OWNER))
            .flatMapMany(owners -> Flux.fromIterable(retainIssuedByOwner(rows, owners)));
    }

    /**
     * Keeps the targets whose grant row was issued by the owner of the row it points at.
     *
     * @param  rows   the grant rows read, each with its target and issuer.
     * @param  owners the owner of each target row that exists.
     * @return        the targets to grant, without duplicates.
     */
    static List<Object> retainIssuedByOwner(final List<Issued> rows, final Map<Object, Object> owners) {

        final List<Object> kept = new ArrayList<>();

        for (final Issued row: rows) {

            if (row.issuer() != null && row.issuer().equals(owners.get(row.target())) && !kept.contains(row.target())) {

                kept.add(row.target());
            }
        }
        return kept;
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

    // A status enum is stored by name; handing the mapping the constant, not the text, keeps the value
    // converted the way every other write of that column is.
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

    /**
     * A grant row's target and the subject that issued it.
     *
     * @param target the identifier of the owned row the grant points at.
     * @param issuer the owner of the grant row, {@code null} when it has none or is not verified.
     */
    record Issued(Object target, @Nullable Object issuer) {}
}
