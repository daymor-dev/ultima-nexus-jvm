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

import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupReply;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.MessageLookupDispatcher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveMessageLookupDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessageLookupDispatcherTest {

    /** The entity the replies name. */
    private static final String ENTITY = "ReceiptEntity";

    /** The key property. */
    private static final String REFERENCE = "reference";

    /** The key the payload names. */
    private static final String KEY = "RC-1";

    /** The request payload naming the key. */
    private static final String PAYLOAD = "{\"reference\":\"RC-1\"}";

    /** The serialized row. */
    private static final String ROW_JSON = "{\"reference\":\"RC-1\",\"body\":\"x\"}";

    /** The tenant the request runs under. */
    private static final String TENANT = "acme";

    /** Reads the key model off a payload and prints a row. */
    private final BaseSerializer<String> serializer = new BaseSerializer<>() {

        @Override
        @SuppressWarnings("unchecked")
        public String serialize(final Object object) {

            return ROW_JSON;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T deserialize(final String data, final Class<T> type) {

            if (PAYLOAD.equals(data)) {

                return (T) Map.of(REFERENCE, KEY);
            }
            return (T) Map.of();
        }
    };

    /** The tenant the lookup observed while it was built. */
    private final AtomicReference<String> observedTenant = new AtomicReference<>();

    @Test
    void shouldReplyWithTheRowWhenTheLookupEmitsIt() {

        StepVerifier.create(dispatcher(key -> publisher(Mono.just(Map.of(REFERENCE, key)))).onLookup(request()))
            .expectNext(LookupReply.found(ENTITY, ROW_JSON))
            .verifyComplete();
    }

    @Test
    void shouldReplyNotFoundWhenTheScopeHidesTheRow() {

        // An owner scope completes the lookup empty for a row of another owner.
        StepVerifier.create(dispatcher(key -> publisher(Mono.empty())).onLookup(request()))
            .expectNext(LookupReply.notFound(ENTITY))
            .verifyComplete();
    }

    @Test
    void shouldReplyNotFoundWhenTheLookupSignalsNotFound() {

        StepVerifier
            .create(
                dispatcher(key -> publisher(Mono.error(new NotFoundException(Object.class, key)))).onLookup(request()))
            .expectNext(LookupReply.notFound(ENTITY))
            .verifyComplete();
    }

    @Test
    void shouldBuildTheLookupInsideTheRequestsTenant() {

        final ReactiveMessageLookupDispatcher<String, Map<String, String>> dispatcher
            = dispatcher(key -> publisher(Mono.empty()));

        StepVerifier.create(dispatcher.onLookup(request())).expectNextCount(1).verifyComplete();

        assertThat(observedTenant.get()).isEqualTo(TENANT);
    }

    @Test
    void shouldRefuseRequestThatNamesNoKey() {

        StepVerifier
            .create(dispatcher(key -> publisher(Mono.empty())).onLookup(new LookupRequest(ENTITY, "{}", TENANT)))
            .expectError(IllegalArgumentException.class)
            .verify();
    }

    @Test
    void shouldSkipRefusedRequestsAndGoOnWithTheNextWhenStreaming() {

        final Flux<Message<LookupRequest>> requests
            = Flux.just(message(new LookupRequest(ENTITY, "{}", TENANT), "c-0"), message(request(), "c-1"));

        StepVerifier.create(dispatcher(key -> publisher(Mono.just(Map.of(REFERENCE, key)))).function().apply(requests))
            .assertNext(
                reply -> assertThat(reply.getHeaders()).containsEntry(MessageLookupDispatcher.CORRELATION_ID, "c-1"))
            .verifyComplete();
    }

    private ReactiveMessageLookupDispatcher<String, Map<String, String>> dispatcher(
        final java.util.function.Function<String, Flow.Publisher<Map<String, String>>> lookup) {

        final InboundTenantBinder tenantBinder = tenant -> {

            observedTenant.set(tenant);
            return () -> {};
        };

        @SuppressWarnings({
            "unchecked", "rawtypes"
        })
        final ReactiveMessageLookupDispatcher<String,
            Map<String, String>> dispatcher = new ReactiveMessageLookupDispatcher<>(serializer, (Class) Map.class,
                model -> model.get(REFERENCE), ENTITY, lookup, new ReactiveInboundActing(tenantBinder,
                    ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()));
        return dispatcher;
    }

    private static Flow.Publisher<Map<String, String>> publisher(final Mono<Map<String, String>> source) {

        return JdkFlowAdapter.publisherToFlowPublisher(source);
    }

    private static LookupRequest request() {

        return new LookupRequest(ENTITY, PAYLOAD, TENANT);
    }

    private static Message<LookupRequest> message(final LookupRequest request, final String correlation) {

        return MessageBuilder.withPayload(request)
            .setHeader(MessageLookupDispatcher.CORRELATION_ID, correlation)
            .build();
    }
}
