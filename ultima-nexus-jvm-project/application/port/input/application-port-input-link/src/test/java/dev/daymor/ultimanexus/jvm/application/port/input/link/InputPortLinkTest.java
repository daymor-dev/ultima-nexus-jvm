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

package dev.daymor.ultimanexus.jvm.application.port.input.link;

import java.io.Serializable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.link.JoinFactory;
import dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputPortLink} default-method semantics —
 * idempotent link, plain unlink, existence check.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortLinkTest {

    /** Sample owner identifier used throughout these tests. */
    private static final long OWNER_ID = 1L;

    /** Sample target identifier used throughout these tests. */
    private static final long TARGET_ID = 2L;

    /** Identifier value with no link present, used to assert negative existence. */
    private static final long ABSENT_ID = 9L;

    @Test
    void shouldDelegateExistsLinkToOutputPort() {

        final InMemoryOutputPort outputPort = new InMemoryOutputPort();
        final TestKey key = new TestKey(OWNER_ID, TARGET_ID);
        outputPort.store.put(key, new TestJoin(key));
        final SampleInputPort inputPort = new SampleInputPort(outputPort);

        assertThat(inputPort.existsLink(key)).isTrue();
        assertThat(inputPort.existsLink(new TestKey(ABSENT_ID, ABSENT_ID))).isFalse();
    }

    @Test
    void shouldSaveJoinEntityWhenLinkAbsent() {

        final InMemoryOutputPort outputPort = new InMemoryOutputPort();
        final SampleInputPort inputPort = new SampleInputPort(outputPort);
        final TestEntity owner = new TestEntity(OWNER_ID);
        final TestEntity target = new TestEntity(TARGET_ID);

        inputPort.link(owner, target);

        assertThat(outputPort.store).containsKey(new TestKey(OWNER_ID, TARGET_ID));
    }

    @Test
    void shouldNotSaveAgainWhenLinkAlreadyPresent() {

        final InMemoryOutputPort outputPort = new InMemoryOutputPort();
        final TestKey key = new TestKey(OWNER_ID, TARGET_ID);
        outputPort.store.put(key, new TestJoin(key));
        final SampleInputPort inputPort = new SampleInputPort(outputPort);
        final TestEntity owner = new TestEntity(OWNER_ID);
        final TestEntity target = new TestEntity(TARGET_ID);

        inputPort.link(owner, target);

        assertThat(outputPort.saveCount).isZero();
    }

    @Test
    void shouldDeleteJoinEntityOnUnlink() {

        final InMemoryOutputPort outputPort = new InMemoryOutputPort();
        final TestKey key = new TestKey(OWNER_ID, TARGET_ID);
        outputPort.store.put(key, new TestJoin(key));
        final SampleInputPort inputPort = new SampleInputPort(outputPort);

        inputPort.unlink(key);

        assertThat(outputPort.store).doesNotContainKey(key);
    }

    /**
     * Minimal {@link Identifiable} record used by the tests.
     *
     * @param id The entity identifier.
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
    private record TestKey(Long ownerId, Long targetId) implements Comparable<TestKey>, Serializable {

        @Override
        public int compareTo(final TestKey other) {

            final int byOwner = Long.compare(ownerId, other.ownerId);

            if (byOwner != 0) {

                return byOwner;
            }
            return Long.compare(targetId, other.targetId);
        }
    }

    /**
     * Minimal join-entity record used by the tests.
     *
     * @param id The composite-key identifier of the join entity.
     */
    private record TestJoin(TestKey id) implements Identifiable<TestKey> {

        @Override
        public TestKey getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<TestKey> other) {

            final TestKey otherId = other.getId();
            return Long.compare(id.ownerId(), otherId.ownerId());
        }
    }

    /**
     * In-memory test double for {@link OutputPortLink}.
     */
    private static final class InMemoryOutputPort implements OutputPortLink<TestEntity, TestEntity, TestJoin, TestKey> {

        /** Backing map for the stored join entities. */
        private final Map<TestKey, TestJoin> store = new HashMap<>();

        /** Counter incremented on every save call. */
        private int saveCount;

        @Override
        public TestJoin saveLink(final TestJoin joinEntity) {

            store.put(joinEntity.id(), joinEntity);
            saveCount++;
            return joinEntity;
        }

        @Override
        public void deleteLinkById(final TestKey key) {

            store.remove(key);
        }

        @Override
        public boolean existsLinkById(final TestKey key) {

            return store.containsKey(key);
        }
    }

    /**
     * Test {@link InputPortLink} with the in-memory output port.
     */
    private static final class SampleInputPort implements InputPortLink<TestEntity, TestEntity, TestJoin, TestKey> {

        /** The output port the input port delegates to. */
        private final InMemoryOutputPort outputPort;

        SampleInputPort(final InMemoryOutputPort outputPort) {

            this.outputPort = outputPort;
        }

        @Override
        public OutputPortLink<TestEntity, TestEntity, TestJoin, TestKey> getOutputPortLink() {

            return outputPort;
        }

        @Override
        public JoinFactory<TestEntity, TestEntity, TestJoin> getJoinFactory() {

            return (owner, target) -> new TestJoin(new TestKey(owner.id(), target.id()));
        }
    }
}
