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

/**
 * Unit tests for {@link JoinFactory} as a functional interface.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JoinFactoryTest {

    /** Sample owner identifier. */
    private static final long OWNER_ID = 1L;

    /** Sample target identifier. */
    private static final long TARGET_ID = 2L;

    @Test
    void shouldComposeJoinFromOwnerAndTargetIds() {

        final JoinFactory<TestEntity, TestEntity, TestJoin> factory = (owner, target) -> new TestJoin(owner, target);

        final TestEntity owner = new TestEntity(OWNER_ID);
        final TestEntity target = new TestEntity(TARGET_ID);

        final TestJoin join = factory.create(owner, target);

        assertThat(join.owner()).isSameAs(owner);
        assertThat(join.target()).isSameAs(target);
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
     * Minimal join-entity record used by the tests.
     *
     * @param owner  The owner-side entity reference.
     * @param target The target-side entity reference.
     */
    private record TestJoin(TestEntity owner, TestEntity target) implements Identifiable<String> {

        @Override
        public String getId() {

            return owner.id() + ":" + target.id();
        }

        @Override
        public int compareTo(final Identifiable<String> other) {

            return getId().compareTo(other.getId());
        }
    }
}
