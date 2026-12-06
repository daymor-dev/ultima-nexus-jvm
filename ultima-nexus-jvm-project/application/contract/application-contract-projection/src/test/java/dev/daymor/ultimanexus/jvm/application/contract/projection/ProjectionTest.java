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

package dev.daymor.ultimanexus.jvm.application.contract.projection;

import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Projection} as a zero-method type marker.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProjectionTest {

    /** Sample identifier used by the fixture projection. */
    private static final UUID SAMPLE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Sample name used by the fixture projection. */
    private static final String SAMPLE_NAME = "Acme Corp";

    @Test
    void shouldBeZeroMethodInterface() {

        assertThat(Projection.class.isInterface()).isTrue();
        assertThat(Projection.class.isAnnotation()).isFalse();
        assertThat(Projection.class.getDeclaredMethods()).isEmpty();
    }

    @Test
    void shouldDeclareSingleTypeParameterBoundedByIdentifiable() {

        assertThat(Projection.class.getTypeParameters()).hasSize(1);

        final Type[] bounds = Projection.class.getTypeParameters()[0].getBounds();

        assertThat(bounds).hasSize(1);
        assertThat(bounds[0].getTypeName()).startsWith(Identifiable.class.getName());
    }

    @Test
    void shouldBeImplementableByRecordViewingEntity() {

        final CompanySummary summary = new CompanySummary(SAMPLE_ID, SAMPLE_NAME);

        assertThat(summary).isInstanceOf(Projection.class);
        assertThat(summary.id()).isEqualTo(SAMPLE_ID);
        assertThat(summary.name()).isEqualTo(SAMPLE_NAME);
        assertThat(Modifier.isFinal(CompanySummary.class.getModifiers())).isTrue();
    }

    /**
     * Minimal {@link Identifiable} entity stand-in used as the
     * projection source type.
     *
     * @param id The entity identifier; nullable for unsaved
     *           instances.
     */
    private record CompanyEntity(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }

    /**
     * Minimal projection record viewing {@link CompanyEntity}.
     *
     * @param id   The entity identifier.
     * @param name The entity name.
     */
    private record CompanySummary(UUID id, String name) implements Projection<CompanyEntity> {

        // Two-leaf scalar projection — no behaviour.
    }
}
