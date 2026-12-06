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

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.RelationalMappingContext;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationalFieldSelection}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalFieldSelectionTest {

    /** A plain column. */
    private static final String NOTE = "note";

    /** A second plain column. */
    private static final String REVOKED_AT = "revokedAt";

    /** The mapped entity every case selects from. */
    private final RelationalPersistentEntity<?> mapped
        = new RelationalMappingContext().getRequiredPersistentEntity(Account.class);

    @Test
    void shouldResolvePlainColumnsInTheOrderGiven() {

        final Set<RelationalPersistentProperty> selected
            = RelationalFieldSelection.of(mapped, new LinkedHashSet<>(List.of(REVOKED_AT, NOTE)));

        assertThat(selected).extracting(RelationalPersistentProperty::getName).containsExactly(REVOKED_AT, NOTE);
    }

    @Test
    void shouldRefuseEmptySelection() {

        final Set<String> none = Set.of();

        assertThatThrownBy(() -> RelationalFieldSelection.of(mapped, none))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseUnknownName() {

        final Set<String> unknown = Set.of("nothing");

        assertThatThrownBy(() -> RelationalFieldSelection.of(mapped, unknown))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("'nothing'");
    }

    @Test
    void shouldRefuseIdentifierVersionAndStructuredProperties() {

        for (final String name: List.of("id", "version", "tags", "owner")) {

            final Set<String> selection = Set.of(name);

            assertThatThrownBy(() -> RelationalFieldSelection.of(mapped, selection)).as(name)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'" + name + "'");
        }
    }

    /**
     * An account with a version, a collection and a nested entity.
     *
     * @param id        the identifier.
     * @param version   the optimistic-locking version.
     * @param note      a plain column.
     * @param revokedAt another plain column.
     * @param tags      a collection.
     * @param owner     a nested entity.
     */
    private record Account(
        @Id Long id, @Version Long version, String note, Instant revokedAt, List<String> tags, Owner owner) {}

    /**
     * A nested entity.
     *
     * @param name its name.
     */
    private record Owner(String name) {}
}
