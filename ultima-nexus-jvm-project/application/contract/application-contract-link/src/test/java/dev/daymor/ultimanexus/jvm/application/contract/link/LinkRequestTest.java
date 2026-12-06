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

package dev.daymor.ultimanexus.jvm.application.contract.link;

import java.util.Comparator;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LinkRequest} canonical-constructor null
 * validation and accessor invariants.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LinkRequestTest {

    /** Sample owner identifier. */
    private static final long OWNER_ID = 1L;

    /** Sample target identifier. */
    private static final long TARGET_ID = 2L;

    /** Sample owner. */
    private static final TestEntity OWNER = new TestEntity(OWNER_ID);

    /** Sample target. */
    private static final TestEntity TARGET = new TestEntity(TARGET_ID);

    /** Sample composite key. */
    private static final TestKey KEY = new TestKey(OWNER_ID, TARGET_ID);

    @Test
    void shouldExposeAllComponentsThroughAccessors() {

        final LinkRequest<TestEntity, TestEntity, TestKey> request = new LinkRequest<>(OWNER, TARGET, KEY);

        assertThat(request.owner()).isSameAs(OWNER);
        assertThat(request.target()).isSameAs(TARGET);
        assertThat(request.key()).isEqualTo(KEY);
    }

    @Test
    void shouldRejectNullOwner() {

        assertThatThrownBy(() -> new LinkRequest<>(null, TARGET, KEY)).isInstanceOf(NullPointerException.class)
            .hasMessage("owner");
    }

    @Test
    void shouldRejectNullTarget() {

        assertThatThrownBy(() -> new LinkRequest<>(OWNER, null, KEY)).isInstanceOf(NullPointerException.class)
            .hasMessage("target");
    }

    @Test
    void shouldRejectNullKey() {

        assertThatThrownBy(() -> new LinkRequest<>(OWNER, TARGET, null)).isInstanceOf(NullPointerException.class)
            .hasMessage("key");
    }

    /**
     * Minimal {@link Identifiable} record used by the tests.
     *
     * @param id The entity identifier; nullable for unsaved
     *           instances.
     */
    private record TestEntity(@Nullable Long id) implements Identifiable<Long> {

        @Override
        public @Nullable Long getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Long> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }

    /**
     * Minimal composite-key record used by the tests.
     *
     * @param ownerId  Owner-side identifier component.
     * @param targetId Target-side identifier component.
     */
    private record TestKey(Long ownerId, Long targetId) {}
}
