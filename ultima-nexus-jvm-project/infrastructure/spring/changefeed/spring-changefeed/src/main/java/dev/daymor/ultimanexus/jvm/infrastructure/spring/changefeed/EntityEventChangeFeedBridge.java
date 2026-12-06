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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityTypeNames;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Turns each committed {@link EntityEvent} into a neutral
 * {@link ChangeEvent} and fans it out through the
 * {@link ChangeFeedPublisher}.
 *
 * <p>
 * The bridge listens on the same {@code AFTER_COMMIT} transactional
 * event the generated service publishes on every write, so a change
 * reaches the feed only after it actually committed — a subscriber never
 * sees a change that later rolled back. The entity's simple class name is
 * the feed's {@code entityType}, its {@link Identifiable} id (or a
 * reflective {@code getId()} fallback) is the {@code entityId}, and the
 * committed entity snapshot is the payload for a create or update; a
 * delete carries no payload, only the id.
 * </p>
 *
 * {@snippet :
 *
 * EntityEventChangeFeedBridge bridge = new EntityEventChangeFeedBridge(changeFeedPublisher);
 * // Spring invokes onEntityEvent(event) after each write commits.
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPublisher
 * @see    EntityEvent
 * @since  0.9.0
 */
public final class EntityEventChangeFeedBridge {

    /** The id accessor probed when the entity is not {@link Identifiable}. */
    private static final String ID_ACCESSOR = "getId";

    /** The feed every committed change is published into. */
    private final ChangeFeedPublisher publisher;

    /** Looks up the declared ownership of an entity, read per change so a late-registered registry is honoured. */
    private final Supplier<@Nullable OwnershipRegistry> ownership;

    /**
     * Creates a bridge forwarding committed changes to the given feed.
     *
     * @param publisher the change-feed publisher, never {@code null}.
     */
    public EntityEventChangeFeedBridge(final ChangeFeedPublisher publisher) {

        this(publisher, () -> null);
    }

    /**
     * Creates a bridge that also attributes each change to the row's owner,
     * so the feed narrows an {@code @OwnedBy} entity to its owner's
     * subscribers.
     *
     * @param publisher the change-feed publisher, never {@code null}.
     * @param ownership supplies the declared ownership of each entity, or
     *                  {@code null} when the application declares none.
     */
    public EntityEventChangeFeedBridge(
        final ChangeFeedPublisher publisher, final Supplier<@Nullable OwnershipRegistry> ownership) {

        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.ownership = Objects.requireNonNull(ownership, "ownership");
    }

    /**
     * Publishes the committed change onto the feed.
     *
     * @param event the committed entity event, never {@code null}.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEntityEvent(final EntityEvent<?> event) {

        final Object entity = event.entity();
        final EventType kind = event.type();
        // The event carries a generated type, but a subscriber names the declared type — the same name the generated
        // stream controller's streamEntityType() reports — so both sides agree through the one shared derivation.
        final String entityType = EntityTypeNames.declaredNameOf(entity.getClass());
        final String entityId = extractId(entity);
        final Object payload = payloadFor(kind, entity);
        publisher.publish(new ChangeEvent(entityType, entityId, kind, payload), audienceOf(entityType, entity));
    }

    private ChangeAudience audienceOf(final String entityType, final Object entity) {

        final OwnershipRegistry registry = ownership.get();

        if (registry == null) {

            return ChangeAudience.shared();
        }
        return registry.policyFor(entityType)
            .map(policy -> ChangeAudiences.of(policy, entity))
            .orElseGet(ChangeAudience::shared);
    }

    @Nullable
    private static Object payloadFor(final EventType kind, final Object entity) {

        if (kind == EventType.DELETED) {

            return null;
        }
        return entity;
    }

    private static String extractId(final Object entity) {

        if (entity instanceof final Identifiable<?> identifiable) {

            return String.valueOf(identifiable.getId());
        }
        return String.valueOf(reflectiveId(entity));
    }

    private static @Nullable Object reflectiveId(final Object entity) {

        try {

            final Method accessor = entity.getClass().getMethod(ID_ACCESSOR);
            return accessor.invoke(entity);
        } catch (final ReflectiveOperationException ignored) {

            return null;
        }
    }
}
