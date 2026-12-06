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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntityOwnershipContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalOwnershipResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalOwnershipResolverTest {

    /** The owned entity's name, as the registry keys it. */
    private static final String ENTITY = "Playlist";

    /** An entity that declared no ownership. */
    private static final String UNOWNED = "Genre";

    /** The column holding the row's owner. */
    private static final String OWNER_COLUMN = "account_id";

    /** The authenticated subject. */
    private static final String ME = "me";

    /** Another subject, whose rows must never appear. */
    private static final String SOMEONE_ELSE = "you";

    /** A filterable column the caller's own criteria names. */
    private static final String NAME_COLUMN = "name";

    /** The administrator role permitted to curate the shared rows. */
    private static final String ADMIN = "ADMIN";

    @Test
    void shouldLeaveTheCallerCriteriaUntouchedWhenTheEntityDeclaresNoOwnership() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedOnly(ME));
        final Criteria requested = Criteria.where(NAME_COLUMN).is("mix");

        final Criteria narrowed = resolver.narrow(UNOWNED, OWNER_COLUMN, "", requested);

        assertThat(narrowed).as("an un-owned entity must not be narrowed at all").isSameAs(requested);
    }

    @Test
    void shouldParenthesiseTheCallerDisjunctionSoTheOwnerCheckCannotBeEscaped() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedOnly(ME));
        final Criteria requested = Criteria.where(NAME_COLUMN).is("mix").or(NAME_COLUMN).is("chill");

        final String rendered = resolver.narrow(ENTITY, OWNER_COLUMN, "", requested).toString();

        // The defect this pins: a flat chain renders `a OR b AND (owner)`, and because SQL AND binds
        // tighter every row matching `a` comes back whoever owns it.
        assertThat(rendered).isEqualTo("(name = 'mix' OR name = 'chill') AND (account_id = 'me')");
    }

    @Test
    void shouldAdmitTheSharedRowsAsOneUnitWhenThePolicyPublishesThem() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedAndShared(ME));

        final String rendered = resolver.scoped(ENTITY, OWNER_COLUMN, "").toString();

        // The disjunction has to stay bracketed: composed into a larger AND unparenthesised, the
        // IS NULL half escapes and admits every unowned row.
        assertThat(rendered).isEqualTo("(account_id = 'me' OR account_id IS NULL)");
    }

    @Test
    void shouldYieldUnsatisfiableCriteriaForTheClosedScopeRatherThanNoCriteria() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.closed());

        final String rendered = resolver.scoped(ENTITY, OWNER_COLUMN, "").toString();

        // Returning empty criteria here would widen the query to every row, which is the opposite
        // of what a closed scope means.
        assertThat(rendered).isEqualTo("account_id IS NULL AND account_id IS NOT NULL");
    }

    @Test
    void shouldReturnEmptyCriteriaForTheUnownedEntitySoItComposesWithoutNarrowing() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedOnly(ME));

        assertThat(resolver.scoped(UNOWNED, OWNER_COLUMN, "").isEmpty()).isTrue();
    }

    @Test
    void shouldPermitWritingTheRowTheSubjectOwns() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedAndShared(ME));

        assertThat(resolver.permitsWrite(ENTITY, ME)).isTrue();
    }

    @Test
    void shouldRefuseWritingAnotherSubjectsRow() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedAndShared(ME));

        assertThat(resolver.permitsWrite(ENTITY, SOMEONE_ELSE)).isFalse();
    }

    @Test
    void shouldRefuseWritingTheSharedRowWhenTheSubjectIsNotSharedWriter() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedAndShared(ME));

        assertThat(resolver.permitsWrite(ENTITY, null)).isFalse();
    }

    @Test
    void shouldPermitWritingTheSharedRowForTheSharedWriter() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedAndSharedWritable(ME));

        assertThat(resolver.permitsWrite(ENTITY, null)).isTrue();
    }

    @Test
    void shouldPermitEveryWriteWhenTheEntityDeclaresNoOwnership() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.closed());

        assertThat(resolver.permitsWrite(UNOWNED, SOMEONE_ELSE)).isTrue();
    }

    @Test
    void shouldReportTheOwnerThatNewRowTakes() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedOnly(ME));

        assertThat(resolver.currentOwner(ENTITY)).contains(ME);
    }

    @Test
    void shouldReportNoOwnerForTheUnownedEntity() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.ownedOnly(ME));

        assertThat(resolver.currentOwner(UNOWNED)).isEmpty();
    }

    @Test
    void shouldReportNoOwnerWhenTheSubjectOwnsNothing() {

        final RelationalOwnershipResolver resolver = resolverFor(OwnershipScope.sharedOnly());

        assertThat(resolver.currentOwner(ENTITY)).isEmpty();
    }

    private static RelationalOwnershipResolver resolverFor(final OwnershipScope scope) {

        final OwnershipPolicy policy = OwnershipPolicy.direct("account", "account.id", List.of(ADMIN), true, "");
        final EntityOwnershipContribution contribution = new EntityOwnershipContribution() {

            @Override
            public String entityName() {

                return ENTITY;
            }

            @Override
            public OwnershipPolicy policy() {

                return policy;
            }
        };

        return new RelationalOwnershipResolver(OwnershipRegistry.of(List.of(contribution)), declared -> scope);
    }
}
