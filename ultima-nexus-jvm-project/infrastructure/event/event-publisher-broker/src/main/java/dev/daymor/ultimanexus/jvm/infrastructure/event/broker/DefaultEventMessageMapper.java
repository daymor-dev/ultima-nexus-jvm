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

package dev.daymor.ultimanexus.jvm.infrastructure.event.broker;

import java.lang.reflect.Method;
import java.time.Clock;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityTypeNames;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventTenantProvider;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Default {@link EventMessageMapper} that flattens an
 * {@link EntityEvent} into a serialized {@link EventMessage} using the
 * application's chosen serializer.
 *
 * <p>
 * The entity snapshot is serialized through the injected
 * {@link BaseSerializer} — the same serializer the rest of the
 * framework uses — so an application configured for DSL-JSON publishes
 * DSL-JSON payloads and one configured for Jackson publishes Jackson
 * payloads. No serializer-specific type leaks into the broker modules
 * that depend on this mapping.
 * </p>
 *
 * <p>
 * The routing discriminator ({@code entityType}) is the entity's
 * simple class name; the ordering key ({@code entityId}) is the
 * entity's identifier, read through the framework's {@link Identifiable}
 * contract when the entity implements it and via a reflective
 * {@code getId()} fallback otherwise. The publish instant comes from
 * the injected {@link Clock}.
 * </p>
 *
 * {@snippet :
 *
 * EventMessageMapper mapper = new DefaultEventMessageMapper(serializer);
 *
 * EventMessage message = mapper.toMessage(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessageMapper
 * @see    BaseSerializer
 * @since  0.9.0
 */
public final class DefaultEventMessageMapper implements EventMessageMapper {

    /** The id accessor name probed when the entity is not Identifiable. */
    private static final String ID_ACCESSOR = "getId";

    /** Serializer producing the wire payload for the entity snapshot. */
    private final BaseSerializer<String> serializer;

    /** Clock supplying the publish instant. */
    private final Clock clock;

    /** Supplies the publishing thread's tenant id, or {@code null} when none. */
    private final EventTenantProvider tenantProvider;

    /**
     * Creates a mapper serializing through the given serializer,
     * timestamping with the system UTC clock, and carrying no tenant.
     *
     * @param serializer the application's chosen serializer, never
     *                   {@code null}.
     */
    public DefaultEventMessageMapper(final BaseSerializer<String> serializer) {

        this(serializer, Clock.systemUTC(), EventTenantProvider.none());
    }

    /**
     * Creates a mapper serializing through the given serializer,
     * timestamping with the given clock, and carrying no tenant.
     *
     * @param serializer the application's chosen serializer, never
     *                   {@code null}.
     * @param clock      the clock supplying the publish instant, never
     *                   {@code null}.
     */
    public DefaultEventMessageMapper(final BaseSerializer<String> serializer, final Clock clock) {

        this(serializer, clock, EventTenantProvider.none());
    }

    /**
     * Creates a mapper serializing through the given serializer,
     * timestamping with the given clock, and stamping each message with
     * the tenant the provider reports at publish time.
     *
     * @param serializer     the application's chosen serializer, never
     *                       {@code null}.
     * @param clock          the clock supplying the publish instant,
     *                       never {@code null}.
     * @param tenantProvider supplies the publishing thread's tenant id,
     *                       or {@code null} when no tenant is active;
     *                       never {@code null} itself.
     */
    public DefaultEventMessageMapper(
        final BaseSerializer<String> serializer, final Clock clock, final EventTenantProvider tenantProvider) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tenantProvider = Objects.requireNonNull(tenantProvider, "tenantProvider");
    }

    @Override
    public <E> EventMessage toMessage(final EntityEvent<E> event) {

        Objects.requireNonNull(event, "event");

        final E entity = event.entity();
        final String entityType = EntityTypeNames.declaredNameOf(entity.getClass());
        final String entityId = extractId(entity);
        final String payload = serializer.serialize(entity);

        return new EventMessage(event.type(), entityType, entityId, payload, clock.instant(),
            tenantProvider.currentTenant());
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
