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

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.messaging.Message;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.link.Linkable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Drives one many-to-many link / unlink use case from inbound
 * {@link EventMessage}s, the broker-neutral peer of the link
 * sub-resource REST endpoints.
 *
 * <p>
 * The REST link endpoints carry the owner id and target id as path
 * variables ({@code PUT /companies/{id}/tags/{targetId}}); over a
 * message the same pair travels in the envelope —
 * {@link EventMessage#entityId()} carries the owner id (the routing /
 * ordering key) and {@link EventMessage#payload()} carries the target
 * id. This dispatcher parses both, materialises the owner and target by
 * id exactly as the REST adapter does (a stub entity bearing only the
 * id), and calls {@link Linkable#link(Identifiable, Identifiable)} or
 * {@link Linkable#unlink(Object)}. Both operations are idempotent, so a
 * duplicate link or an absent-link unlink is a no-op — fitting
 * fire-and-forget delivery.
 * </p>
 *
 * <p>
 * Like {@link MessageCommandDispatcher} it names no broker: a generated
 * per-relationship consumer bean unwraps the transport message and calls
 * {@link #onLink(EventMessage)} / {@link #onUnlink(EventMessage)} here,
 * so the same logic serves any binder. Each instance is bound to a
 * single relationship's link service.
 * </p>
 *
 * {@snippet :
 * LinkCommandDispatcher<CompanyEntity, TagEntity, UUID, UUID,
 *     CompanyTagId> dispatcher = new LinkCommandDispatcher<>(companyTagService, UUID::fromString, UUID::fromString,
 *         ownerId -> CompanyEntity.builder().id(ownerId).build(), targetId -> TagEntity.builder().id(targetId).build(),
 *         CompanyTagId::new);
 *
 * dispatcher.onLink(linkMessage);     // owner id + target id -> link(owner, target)
 * dispatcher.onUnlink(unlinkMessage); // owner id + target id -> unlink(new CompanyTagId(owner, target))
 * }
 *
 * @param  <O>  the owner entity type.
 * @param  <T>  the target entity type.
 * @param  <IO> the owner id type.
 * @param  <IT> the target id type.
 * @param  <K>  the composite-key type identifying the link.
 * @author      Malcolm Rozé
 * @see         Linkable
 * @see         MessageCommandDispatcher
 * @since       0.9.0
 */
public final class LinkCommandDispatcher<O extends Identifiable<?>, T extends Identifiable<?>, IO, IT, K> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** The link service the inbound commands drive. */
    private final Linkable<O, T, K> port;

    /** Parses the owner id string carried by the message. */
    private final Function<String, IO> ownerIdParser;

    /** Parses the target id string carried by the message. */
    private final Function<String, IT> targetIdParser;

    /** Materialises an owner stub entity bearing only the parsed id. */
    private final Function<IO, O> ownerFactory;

    /** Materialises a target stub entity bearing only the parsed id. */
    private final Function<IT, T> targetFactory;

    /** Builds the composite key from the owner / target id pair. */
    private final BiFunction<IO, IT, K> keyFactory;

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /**
     * Creates a dispatcher for one relationship's link service with no
     * tenant binding — equivalent to passing
     * {@link InboundTenantBinder#noop()}.
     *
     * @param port           the link service, never {@code null}.
     * @param ownerIdParser  the owner-id parser, never {@code null}.
     * @param targetIdParser the target-id parser, never {@code null}.
     * @param ownerFactory   the owner stub factory, never {@code null}.
     * @param targetFactory  the target stub factory, never {@code null}.
     * @param keyFactory     the composite-key factory, never {@code null}.
     */
    public LinkCommandDispatcher(
        final Linkable<O, T, K> port, final Function<String, IO> ownerIdParser,
        final Function<String, IT> targetIdParser, final Function<IO, O> ownerFactory,
        final Function<IT, T> targetFactory, final BiFunction<IO, IT, K> keyFactory) {

        this(port, ownerIdParser, targetIdParser, ownerFactory, targetFactory, keyFactory, InboundTenantBinder.noop());
    }

    /**
     * Creates a dispatcher for one relationship's link service, restoring
     * each inbound message's tenant for the command's duration.
     *
     * @param port           the link service, never {@code null}.
     * @param ownerIdParser  the owner-id parser, never {@code null}.
     * @param targetIdParser the target-id parser, never {@code null}.
     * @param ownerFactory   the owner stub factory, never {@code null}.
     * @param targetFactory  the target stub factory, never {@code null}.
     * @param keyFactory     the composite-key factory, never {@code null}.
     * @param tenantBinder   the binder re-establishing the message's
     *                       tenant, never {@code null}.
     */
    public LinkCommandDispatcher(
        final Linkable<O, T, K> port, final Function<String, IO> ownerIdParser,
        final Function<String, IT> targetIdParser, final Function<IO, O> ownerFactory,
        final Function<IT, T> targetFactory, final BiFunction<IO, IT, K> keyFactory,
        final InboundTenantBinder tenantBinder) {

        this.port = Objects.requireNonNull(port, "port");
        this.ownerIdParser = Objects.requireNonNull(ownerIdParser, "ownerIdParser");
        this.targetIdParser = Objects.requireNonNull(targetIdParser, "targetIdParser");
        this.ownerFactory = Objects.requireNonNull(ownerFactory, "ownerFactory");
        this.targetFactory = Objects.requireNonNull(targetFactory, "targetFactory");
        this.keyFactory = Objects.requireNonNull(keyFactory, "keyFactory");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
    }

    /**
     * Links the owner the message's id refers to with the target its
     * payload refers to. Idempotent — a duplicate link is a no-op.
     *
     * @param message the inbound link command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onLink(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final IO ownerId = ownerIdParser.apply(message.entityId());
            final IT targetId = targetIdParser.apply(message.payload());
            port.link(ownerFactory.apply(ownerId), targetFactory.apply(targetId));
        }
    }

    /**
     * Removes the link between the owner the message's id refers to and
     * the target its payload refers to. Idempotent — an absent link is a
     * no-op.
     *
     * @param message the inbound unlink command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onUnlink(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final IO ownerId = ownerIdParser.apply(message.entityId());
            final IT targetId = targetIdParser.apply(message.payload());
            port.unlink(keyFactory.apply(ownerId, targetId));
        }
    }

    /**
     * Returns a consumer that unwraps an inbound message and links the
     * pair, for binding to a broker destination.
     *
     * @return the link consumer.
     */
    public Consumer<Message<EventMessage>> linkConsumer() {

        return message -> onLink(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and unlinks the
     * pair, for binding to a broker destination.
     *
     * @return the unlink consumer.
     */
    public Consumer<Message<EventMessage>> unlinkConsumer() {

        return message -> onUnlink(message.getPayload());
    }
}
