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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupReply;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupRequest;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.MessageLookupDispatcher;

/**
 * Answers a {@link LookupRequest} on the reactive stack: the request/reply read of the reactive message-driven input.
 *
 * <p>
 * The peer of {@link MessageLookupDispatcher}. The lookup runs in the tenant the request names and as the configured
 * messaging principal, through the {@link ReactiveInboundActing} every reactive command uses, so an owned entity is
 * read
 * in the principal's ownership scope. A row that scope hides completes the lookup empty, and the reply is
 * {@link LookupReply.Outcome#NOT_FOUND} exactly as for an absent key. A request that names no key property is refused:
 * the refusal is logged and the request skipped, as the reactive commands do, and the stream goes on.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveMessageLookupDispatcher<String, ReceiptModel> dispatcher = new ReactiveMessageLookupDispatcher<>(serializer,
 *     ReceiptModel.class, ReceiptModel::reference, "ReceiptEntity", service::findByBusinessKey, acting);
 *
 * Function<Flux<Message<LookupRequest>>, Flux<Message<LookupReply>>> function = dispatcher.function();
 * }
 *
 * @param  <K> the business-key value type.
 * @param  <M> the model type.
 * @author     Malcolm Rozé
 * @see        MessageLookupDispatcher
 * @since      0.9.0
 */
public final class ReactiveMessageLookupDispatcher<K, M> {

    /** Logs each request the consumer refused and skipped. */
    private static final Logger LOG = LoggerFactory.getLogger(ReactiveMessageLookupDispatcher.class);

    /** Serializes the model the request names its key in, and the row the reply carries. */
    private final BaseSerializer<String> serializer;

    /** The model type each request payload is deserialized into. */
    private final Class<M> modelClass;

    /** Reads the key off the model the request payload names it in. */
    private final Function<M, K> keyOf;

    /** The entity name the reply carries. */
    private final String entityType;

    /** The lookup the key is read through, in the scope the acting context establishes. */
    private final Function<K, Flow.Publisher<M>> lookup;

    /** The tenant and principal context the lookup runs in. */
    private final ReactiveInboundActing acting;

    /**
     * Creates a dispatcher over an entity's reactive find-by-business-key use case.
     *
     * @param serializer the application's serializer, never {@code null}.
     * @param modelClass the model type the payload is read into, never {@code null}.
     * @param keyOf      reads the key off that model, never {@code null}; it answers {@code null} for a key the payload
     *                   leaves out.
     * @param entityType the entity name the reply carries, never {@code null}.
     * @param lookup     the lookup, which completes empty or errors with a not-found for a row the scope hides, never
     *                   {@code null}.
     * @param acting     the tenant and principal context, never {@code null}.
     */
    public ReactiveMessageLookupDispatcher(
        final BaseSerializer<String> serializer, final Class<M> modelClass, final Function<M, K> keyOf,
        final String entityType, final Function<K, Flow.Publisher<M>> lookup, final ReactiveInboundActing acting) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.keyOf = Objects.requireNonNull(keyOf, "keyOf");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.acting = Objects.requireNonNull(acting, "acting");
    }

    /**
     * Answers one lookup request.
     *
     * @param  request the request, never {@code null}.
     * @return         the reply, or an error when the request names no key.
     */
    public Mono<LookupReply> onLookup(final LookupRequest request) {

        Objects.requireNonNull(request, "request");

        return Mono.defer(() -> {

            final K key = keyOf.apply(serializer.deserialize(request.payload(), modelClass));

            if (key == null) {

                return Mono.error(new IllegalArgumentException("A lookup names the business key of " + entityType));
            }
            return acting.run(request.tenant(), () -> lookup.apply(key))
                .next()
                .map(row -> LookupReply.found(entityType, serializer.serialize(row)))
                .onErrorResume(NotFoundException.class, absent -> Mono.empty())
                .defaultIfEmpty(LookupReply.notFound(entityType));
        });
    }

    /**
     * Returns the function a Spring Cloud Stream binding drives: it answers each request message with a reply message
     * carrying the request's correlation id, and skips a request it refuses.
     *
     * @return the request/reply function.
     */
    public Function<Flux<Message<LookupRequest>>, Flux<Message<LookupReply>>> function() {

        return messages -> messages.concatMap(message -> onLookup(message.getPayload()).map(reply -> {

            final MessageBuilder<LookupReply> builder = MessageBuilder.withPayload(reply);
            final Object correlation = message.getHeaders().get(MessageLookupDispatcher.CORRELATION_ID);

            if (correlation != null) {

                builder.setHeader(MessageLookupDispatcher.CORRELATION_ID, correlation);
            }
            return builder.build();
        }).onErrorResume(failure -> {

            LOG.error("Reactive lookup request refused and skipped", failure);
            return Mono.empty();
        }));
    }
}
