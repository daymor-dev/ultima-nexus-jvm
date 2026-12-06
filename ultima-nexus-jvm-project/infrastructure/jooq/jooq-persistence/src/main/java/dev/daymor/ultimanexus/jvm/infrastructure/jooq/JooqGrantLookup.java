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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;

/**
 * Finds the rows other subjects granted a subject read access to, by reading the grant entity's table through
 * jOOQ.
 *
 * <p>
 * A jOOQ entity has no mapped class, so the grant carries the names of the table and its columns as the schema
 * declares them: the grant's entity type is the table name and its three properties are column names. The grant
 * rows are read directly rather than through the grant entity's generated adapter: that adapter narrows every
 * read to the caller's own rows, and the question asked here is about rows the caller does not own.
 * </p>
 *
 * <p>
 * A subject with no grant gets an empty result, never an error, and a grant row whose target is {@code null}
 * opens nothing.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipGrantLookup lookup = new JooqGrantLookup(dsl, Set.of("checklist_share"));
 *
 * List<Object> opened = lookup.grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipGrantLookup
 * @since  0.9.0
 */
public final class JooqGrantLookup implements OwnershipGrantLookup {

    /** The grant argument's name. */
    private static final String GRANT_ARG = "grant";

    /** The alias of the grant table in the verifying join. */
    private static final String GRANT_ALIAS = "grant_row";

    /** The alias of the owned table in the verifying join. */
    private static final String OWNED_ALIAS = "owned_row";

    /** The context the grant rows are read with. */
    private final DSLContext dsl;

    /** The tables of the grant entities this lookup answers for. */
    private final Set<String> tables;

    /**
     * Creates a lookup over the grant tables of one application.
     *
     * @param context     the jOOQ context.
     * @param grantTables the names of the grant entities' tables it answers for.
     */
    public JooqGrantLookup(final DSLContext context, final Set<String> grantTables) {

        this.dsl = Objects.requireNonNull(context, "context");
        this.tables = Set.copyOf(Objects.requireNonNull(grantTables, "grantTables"));
    }

    @Override
    public boolean supports(final ReadGrant grant) {

        return tables.contains(Objects.requireNonNull(grant, GRANT_ARG).entityType());
    }

    @Override
    public List<Object> grantedTargets(final ReadGrant grant, final Object subject) {

        Objects.requireNonNull(grant, GRANT_ARG);
        Objects.requireNonNull(subject, "subject");
        final Field<Object> target = DSL.field(DSL.name(grant.targetProperty()));
        Condition condition = DSL.field(DSL.name(grant.subjectProperty())).eq(subject).and(target.isNotNull());

        if (grant.conditional()) {

            condition = condition.and(DSL.field(DSL.name(grant.whenProperty())).in(grant.whenValues()));
        }

        if (!grant.verifiesIssuer()) {

            return List.copyOf(dsl.selectDistinct(target)
                .from(DSL.table(DSL.name(grant.entityType())))
                .where(condition)
                .fetch(target));
        }
        // A grant counts only when its issuer, the grant row's own owner, is the owner of the row it opens: the
        // grant table is joined to the owned table on the target and the issuer column must equal the owner.
        final Table<?> grants = DSL.table(DSL.name(grant.entityType())).as(GRANT_ALIAS);
        final Table<?> owned = DSL.table(DSL.name(grant.targetType())).as(OWNED_ALIAS);
        final Field<Object> grantTarget = DSL.field(DSL.name(GRANT_ALIAS, grant.targetProperty()));
        final Field<Object> issuer = DSL.field(DSL.name(GRANT_ALIAS, grant.issuerProperty()));
        final Field<Object> ownedId = DSL.field(DSL.name(OWNED_ALIAS, "id"));
        final Field<Object> ownedOwner = DSL.field(DSL.name(OWNED_ALIAS, grant.targetOwner()));
        Condition verified = DSL.field(DSL.name(GRANT_ALIAS, grant.subjectProperty()))
            .eq(subject)
            .and(grantTarget.eq(ownedId))
            .and(issuer.eq(ownedOwner));

        if (grant.conditional()) {

            verified = verified.and(DSL.field(DSL.name(GRANT_ALIAS, grant.whenProperty())).in(grant.whenValues()));
        }
        return List.copyOf(dsl.selectDistinct(ownedId)
            .from(grants)
            .join(owned)
            .on(DSL.trueCondition())
            .where(verified)
            .fetch(ownedId));
    }

    @Override
    public List<OwnershipPreviewRow> targetFields(final ReadGrant grant, final List<Object> ids) {

        Objects.requireNonNull(grant, GRANT_ARG);

        if (ids.isEmpty()) {

            return List.of();
        }
        final Field<Object> id = DSL.field(DSL.name("id"));
        final List<Field<Object>> fields = new ArrayList<>();
        fields.add(id);

        for (final String column: grant.previewFields()) {

            fields.add(DSL.field(DSL.name(column)));
        }
        final List<OwnershipPreviewRow> rows = new ArrayList<>();

        for (final Record row: dsl.select(fields).from(DSL.table(DSL.name(grant.targetType()))).where(id.in(ids))) {

            rows.add(new OwnershipPreviewRow(row.get(id), row.intoList().subList(1, fields.size())));
        }
        return rows;
    }
}
