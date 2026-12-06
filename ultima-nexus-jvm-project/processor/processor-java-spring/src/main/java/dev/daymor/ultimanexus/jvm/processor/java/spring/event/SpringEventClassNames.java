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

package dev.daymor.ultimanexus.jvm.processor.java.spring.event;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's
 * domain-event types emitted into generated code.
 *
 * <p>
 * Mirrors the {@code SpringCacheClassNames} convention: the event
 * weave and the per-entity event-record emitter reference these
 * constants rather than inlining {@code ClassName.get(package, name)}
 * string pairs.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringEventClassNames.EVENT_PUBLISHER_PORT, "eventPublisher").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringEventClassNames {

    /** {@code EntityEvent} — the framework's vendor-neutral event-snapshot carrier. */
    public static final ClassName ENTITY_EVENT = ClassName.get(Packages.CONTRACT_EVENT, "EntityEvent");

    /** {@code EventPublisherPort} — the outbound event-publication seam injected into the service. */
    public static final ClassName EVENT_PUBLISHER_PORT = ClassName.get(Packages.CONTRACT_EVENT, "EventPublisherPort");

    /** {@code EventMessage} — the vendor-neutral inbound/outbound wire shape. */
    public static final ClassName EVENT_MESSAGE = ClassName.get(Packages.CONTRACT_EVENT, "EventMessage");

    /** {@code InboundEventMessageMapper} — rebuilds a model from an inbound message payload. */
    public static final ClassName INBOUND_EVENT_MESSAGE_MAPPER
        = ClassName.get(Packages.CONTRACT_EVENT, "InboundEventMessageMapper");

    /** {@code InboundTenantBinder} — re-establishes the message's tenant on the consumer. */
    public static final ClassName INBOUND_TENANT_BINDER = ClassName.get(Packages.CONTRACT_EVENT, "InboundTenantBinder");

    /** {@code InboundPrincipalBinder} — binds the configured principal into the security context. */
    public static final ClassName INBOUND_PRINCIPAL_BINDER
        = ClassName.get(Packages.CONTRACT_EVENT, "InboundPrincipalBinder");

    /** {@code LookupRequest} — the request of a lookup by business key over messaging. */
    public static final ClassName LOOKUP_REQUEST = ClassName.get(Packages.CONTRACT_EVENT, "LookupRequest");

    /** {@code LookupReply} — the reply of a lookup by business key over messaging. */
    public static final ClassName LOOKUP_REPLY = ClassName.get(Packages.CONTRACT_EVENT, "LookupReply");

    /**
     * {@code MessageLookupDispatcher} — answers a lookup request through the entity's find-by-business-key use case.
     */
    public static final ClassName MESSAGE_LOOKUP_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "MessageLookupDispatcher");

    /** {@code BaseSerializer} — the application's serializer. */
    public static final ClassName BASE_SERIALIZER
        = ClassName.get("dev.daymor.ultimanexus.jvm.adapter.serializer", "BaseSerializer");

    /** {@code MessagingPrincipal} — the configured principal inbound broker commands are written as. */
    public static final ClassName MESSAGING_PRINCIPAL = ClassName.get(Packages.CONTRACT_EVENT, "MessagingPrincipal");

    /** {@code MessageCommandDispatcher} — drives the write use cases from inbound messages. */
    public static final ClassName MESSAGE_COMMAND_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "MessageCommandDispatcher");

    /** {@code MessageChildrenCreationDispatcher} — drives the creation of a parent with its children. */
    public static final ClassName CHILDREN_MESSAGE_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "MessageChildrenCreationDispatcher");

    /** {@code WritePorts} — the write use-case ports the dispatcher drives, bundled. */
    public static final ClassName MESSAGE_WRITE_PORTS = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "WritePorts");

    /** {@code ActionCommandDispatcher} — drives one business-action use case from inbound messages. */
    public static final ClassName ACTION_COMMAND_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "ActionCommandDispatcher");

    /** {@code LinkCommandDispatcher} — drives one link / unlink use case from inbound messages. */
    public static final ClassName LINK_COMMAND_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "LinkCommandDispatcher");

    /** {@code BulkCommandDispatcher} — drives the body-driven bulk use cases from inbound messages. */
    public static final ClassName BULK_COMMAND_DISPATCHER
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "BulkCommandDispatcher");

    /** {@code BulkPorts} — the bulk use-case ports the bulk dispatcher drives, bundled. */
    public static final ClassName BULK_PORTS = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "BulkPorts");

    /** {@code BulkDispatchPolicy} — the bulk dispatcher's limits and delivery semantic, bundled. */
    public static final ClassName BULK_DISPATCH_POLICY
        = ClassName.get(Packages.EVENT_CONSUMER_MESSAGING, "BulkDispatchPolicy");

    /** {@code BulkDeliverySemantic} — how a failed bulk batch is handled (dead-letter / log / off). */
    public static final ClassName BULK_DELIVERY_SEMANTIC = ClassName.get(Packages.ANNOTATION, "BulkDeliverySemantic");

    /** {@code Message} — Spring's inbound-payload envelope. */
    public static final ClassName SPRING_MESSAGE = ClassName.get(Packages.SPRING_MESSAGING, "Message");

    private SpringEventClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer event contract package. */
        static final String CONTRACT_EVENT = "dev.daymor.ultimanexus.jvm.application.contract.event";

        /** Infrastructure package of the broker-neutral message-driven input runtime. */
        static final String EVENT_CONSUMER_MESSAGING
            = "dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging";

        /** Spring messaging package supplying the {@code Message} envelope. */
        static final String SPRING_MESSAGING = "org.springframework.messaging";

        /** Framework annotation package supplying {@code BulkDeliverySemantic}. */
        static final String ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation";

        private Packages() {

            // Not instantiable
        }
    }
}
