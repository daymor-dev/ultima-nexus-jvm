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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.link.Linkable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link LinkCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class LinkCommandDispatcherTest {

    /** Entity-type routing discriminator carried by the message. */
    private static final String ENTITY_TYPE = "CompanyTag";

    /** Fixed publish instant carried by the message. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The owner id the link command targets. */
    private static final UUID OWNER_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The target id the link command targets. */
    private static final UUID TARGET_ID = UUID.fromString("99999999-e89b-12d3-a456-426614174000");

    /** The link service the command drives. */
    @Mock
    private Linkable<Owner, Target, Key> port;

    @Test
    void shouldLinkOwnerAndTargetWhenLinkCommandReceived() {

        final EventMessage message = message();

        dispatcher().onLink(message);

        then(port).should().link(new Owner(OWNER_ID), new Target(TARGET_ID));
    }

    @Test
    void shouldUnlinkByCompositeKeyWhenUnlinkCommandReceived() {

        final EventMessage message = message();

        dispatcher().onUnlink(message);

        then(port).should().unlink(new Key(OWNER_ID, TARGET_ID));
    }

    @Test
    void shouldBindMessageTenantForTheCommandDurationAndClearAfter() {

        final EventMessage message = tenantMessage();
        final RecordingTenantBinder binder = new RecordingTenantBinder();

        new LinkCommandDispatcher<>(port, UUID::fromString, UUID::fromString, Owner::new, Target::new, Key::new, binder)
            .onLink(message);

        assertThat(binder.bound).as("the message tenant is bound for the command").containsExactly(TENANT);
        assertThat(binder.cleared).as("the binding is cleared after the command").isTrue();
        then(port).should().link(new Owner(OWNER_ID), new Target(TARGET_ID));
    }

    private LinkCommandDispatcher<Owner, Target, UUID, UUID, Key> dispatcher() {

        return new LinkCommandDispatcher<>(port, UUID::fromString, UUID::fromString, Owner::new, Target::new, Key::new);
    }

    private static EventMessage message() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, OWNER_ID.toString(), TARGET_ID.toString(), WHEN);
    }

    private static EventMessage tenantMessage() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, OWNER_ID.toString(), TARGET_ID.toString(), WHEN,
            TENANT);
    }

    /** Records every tenant bound and whether the scope was closed. */
    private static final class RecordingTenantBinder implements InboundTenantBinder {

        /** The tenants passed to {@link #bind(String)}. */
        private final List<String> bound = new ArrayList<>();

        /** Whether the returned scope was closed. */
        private boolean cleared;

        @Override
        public Scope bind(final @Nullable String tenant) {

            if (tenant != null) {

                bound.add(tenant);
            }
            return () -> cleared = true;
        }
    }

    /**
     * A stub owner entity bearing only its id.
     *
     * @param id the owner id.
     */
    private record Owner(UUID id) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }
    }

    /**
     * A stub target entity bearing only its id.
     *
     * @param id the target id.
     */
    private record Target(UUID id) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }
    }

    /**
     * A stub composite key for the owner / target pair.
     *
     * @param ownerId  the owner id.
     * @param targetId the target id.
     */
    private record Key(UUID ownerId, UUID targetId) implements Comparable<Key>, Serializable {

        @Override
        public int compareTo(final Key other) {

            return ownerId.compareTo(other.ownerId);
        }
    }
}
