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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnershipConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipConfigTest {

    /** A scalar owning property. */
    private static final String SCALAR = "ownerId";

    /** The published-flag property. */
    private static final String PUBLISHED = "shared";

    /** A relationship owning property. */
    private static final String RELATIONSHIP = "account";

    /** The foreign-key column a relationship owner narrows on. */
    private static final String RELATIONSHIP_COLUMN = "account_id";

    /** The relationship's id path, which resolves to the same foreign key. */
    private static final String RELATIONSHIP_ID_PATH = "account.id";

    /** The administrator role permitted to curate the shared rows. */
    private static final String ADMIN = "ADMIN";

    /** Argument naming the owning property as a to-one relationship. */
    private static final boolean IS_RELATIONSHIP = true;

    /** Argument naming the owning property as a plain scalar. */
    private static final boolean IS_SCALAR = false;

    @Test
    void shouldReportNoOwnershipForTheAbsentConfiguration() {

        final OwnershipConfig absent = OwnershipConfig.none();

        assertThat(absent.enabled()).isFalse();
        assertThat(absent.ownerProperty()).isEmpty();
        assertThat(absent.hasSharedWriters()).isFalse();
    }

    @Test
    void shouldKeepTheScalarPropertyAsItsOwnColumn() {

        assertThat(owned(SCALAR).ownerColumn(IS_SCALAR)).isEqualTo(SCALAR);
    }

    @Test
    void shouldMapTheRelationshipPropertyToItsForeignKeyColumn() {

        // A relationship field is not a column: narrowing on "account" would name nothing the
        // migration created, so it has to land on the foreign key.
        assertThat(owned(RELATIONSHIP).ownerColumn(IS_RELATIONSHIP)).isEqualTo(RELATIONSHIP_COLUMN);
    }

    @Test
    void shouldMapTheDottedRelationshipPathToTheSameForeignKeyColumn() {

        assertThat(owned(RELATIONSHIP_ID_PATH).ownerColumn(IS_RELATIONSHIP)).isEqualTo(RELATIONSHIP_COLUMN);
    }

    @Test
    void shouldQuoteAnOwnerColumnThatCollidesWithReservedWord() {

        // The migration quotes a reserved column name, so an unquoted predicate on it matches
        // nothing at all rather than failing — the leak is silent.
        assertThat(owned("owner").ownerColumn(IS_SCALAR)).isEqualTo("\"owner\"");
    }

    @Test
    void shouldQuoteTheReservedRelationshipForeignKey() {

        assertThat(owned("user").ownerColumn(IS_RELATIONSHIP)).isEqualTo("user_id");
    }

    @Test
    void shouldReturnNoColumnWhenOwnershipIsAbsent() {

        assertThat(OwnershipConfig.none().ownerColumn(IS_SCALAR)).isEmpty();
    }

    @Test
    void shouldNarrowTheScalarOwnerWithoutJoin() {

        assertThat(owned(SCALAR).narrowableWithoutJoin(IS_SCALAR)).isTrue();
    }

    @Test
    void shouldNarrowTheToOneRelationshipOwnerWithoutJoin() {

        assertThat(owned(RELATIONSHIP).narrowableWithoutJoin(IS_RELATIONSHIP)).isTrue();
    }

    @Test
    void shouldNarrowTheRelationshipIdPathBecauseTheForeignKeyHoldsIt() {

        assertThat(owned(RELATIONSHIP_ID_PATH).narrowableWithoutJoin(IS_RELATIONSHIP)).isTrue();
    }

    @Test
    void shouldRefuseToNarrowThePathReachingPastTheRelationship() {

        // "account.username" names a column on the related table, which only a join could reach.
        assertThat(owned("account.username").narrowableWithoutJoin(IS_RELATIONSHIP)).isFalse();
    }

    @Test
    void shouldNarrowTheDottedPathWhoseOwningPropertyIsScalar() {

        // Without a relationship there is nothing to join to, so the extra segments name nothing
        // the query has to reach.
        assertThat(owned("ownerId.whatever").narrowableWithoutJoin(IS_SCALAR)).isTrue();
    }

    @Test
    void shouldTreatTheAbsentConfigurationAsNarrowable() {

        // Nothing to enforce cannot be unenforceable, and reporting otherwise would fail the build
        // for every entity that declares no ownership.
        assertThat(OwnershipConfig.none().narrowableWithoutJoin(IS_RELATIONSHIP)).isTrue();
    }

    @Test
    void shouldReportSharedWritersWhenTheRoleMayCurateTheSharedRows() {

        assertThat(new OwnershipConfig(true, SCALAR, List.of(ADMIN), true, "", "").hasSharedWriters()).isTrue();
    }

    @Test
    void shouldReportTheOwningPropertyOfTheDottedPath() {

        assertThat(owned(RELATIONSHIP_ID_PATH).ownerProperty()).isEqualTo(RELATIONSHIP);
        assertThat(owned(RELATIONSHIP_ID_PATH).reachesThroughRelationship()).isTrue();
    }

    @Test
    void shouldReportNoPublishedColumnWhenRowsCannotBePublished() {

        assertThat(owned(SCALAR).publishable()).isFalse();
        assertThat(owned(SCALAR).publishedColumn()).isEmpty();
    }

    @Test
    void shouldResolveThePublishedFlagToItsOwnColumn() {

        final OwnershipConfig publishing = new OwnershipConfig(true, SCALAR, List.of(), true, PUBLISHED, "");

        assertThat(publishing.publishable()).isTrue();
        assertThat(publishing.publishedColumn()).isEqualTo(PUBLISHED);
    }

    private static OwnershipConfig owned(final String ownerPath) {

        return new OwnershipConfig(true, ownerPath, List.of(), true, "", "");
    }
}
