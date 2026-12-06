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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for the {@link CompanyEntity} identity contract — the
 * Hibernate-proxy-aware {@code equals} / {@code hashCode} /
 * {@code compareTo} on non-proxy instances and the builder
 * round-trip. No Spring context or persistence is involved.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CompanyEntityTest {

    /** Fixed identifier shared across the identity assertions. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** Sample company name. */
    private static final String NAME = "Acme";

    private static CompanyEntity entityWithId(final UUID id) {

        return CompanyEntity.builder().id(id).name(NAME).status(CompanyStatus.ACTIVE).build();
    }

    @Test
    void shouldPreserveAllScalarPropertiesOnBuilderRoundTrip() {

        final CompanyEntity original = entityWithId(ID);

        final CompanyEntity copy = original.toBuilder().build();

        assertThat(copy.getId()).isEqualTo(ID);
        assertThat(copy.getName()).isEqualTo(NAME);
        assertThat(copy.getStatus()).isEqualTo(CompanyStatus.ACTIVE);
    }

    @Test
    void shouldBeEqualWhenSameId() {

        final CompanyEntity left = entityWithId(ID);
        final CompanyEntity right = entityWithId(ID);

        assertThat(left).isEqualTo(right);
        assertThat(left).hasSameHashCodeAs(right);
    }

    @Test
    void shouldNotBeEqualWhenDifferentId() {

        final CompanyEntity left = entityWithId(ID);
        final CompanyEntity right = entityWithId(UUID.randomUUID());

        assertThat(left).isNotEqualTo(right);
    }

    @Test
    void shouldNotBeEqualToNull() {

        final CompanyEntity entity = entityWithId(ID);

        assertThat(entity).isNotEqualTo(null);
    }

    @Test
    void shouldCompareEqualWhenSameId() {

        final CompanyEntity left = entityWithId(ID);
        final CompanyEntity right = entityWithId(ID);

        assertThat(left.compareTo(right)).isZero();
    }

    @Test
    void shouldThrowWhenComparedToNull() {

        final CompanyEntity entity = entityWithId(ID);

        assertThatThrownBy(() -> entity.compareTo(null)).isInstanceOf(NullPointerException.class);
    }
}
