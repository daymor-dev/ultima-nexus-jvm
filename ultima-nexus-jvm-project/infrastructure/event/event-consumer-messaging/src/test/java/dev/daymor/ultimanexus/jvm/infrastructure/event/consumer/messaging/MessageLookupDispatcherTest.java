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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupReply;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupRequest;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link MessageLookupDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class MessageLookupDispatcherTest {

    /** The entity the replies name. */
    private static final String ENTITY = "CourierEntity";

    /** The request payload naming the key. */
    private static final String PAYLOAD = "{\"reference\":\"CR-1\"}";

    /** The key property. */
    private static final String REFERENCE = "reference";

    /** A header that must not steer the reply. */
    private static final String REPLY_TO = "replyTo";

    /** The key the payload names. */
    private static final String KEY = "CR-1";

    /** The tenant the request runs under. */
    private static final String TENANT = "acme";

    /** The row the use case finds. */
    private static final Map<String, String> ROW = Map.of(REFERENCE, KEY);

    /** The serializer rebuilding the key model and printing the row. */
    @Mock
    private BaseSerializer<String> serializer;

    /** The lookup use case. */
    @Mock
    private InputPortFindByBusinessKey<String, Map<String, String>> port;

    /** The binder re-establishing tenant and principal. */
    @Mock
    private InboundTenantBinder tenantBinder;

    /** The scope the binder opens: a mock of the resource the code under test must release. */
    @Mock
    private InboundTenantBinder.Scope scope;

    @Test
    void shouldReplyWithTheSerializedRowWhenFound() {

        givenKeyModel();
        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(KEY)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(PAYLOAD);

        final LookupReply reply = dispatcher().onLookup(new LookupRequest(ENTITY, PAYLOAD, TENANT));

        assertThat(reply).isEqualTo(LookupReply.found(ENTITY, PAYLOAD));
    }

    @Test
    void shouldReplyNotFoundWhenNoVisibleRowHoldsTheKey() {

        givenKeyModel();
        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(KEY)).willThrow(new NotFoundException(Object.class, KEY));

        final LookupReply reply = dispatcher().onLookup(new LookupRequest(ENTITY, PAYLOAD, TENANT));

        // A hidden row and an absent one are the same reply: it carries neither the key nor a reason.
        assertThat(reply).isEqualTo(LookupReply.notFound(ENTITY));
    }

    @Test
    void shouldReleaseTheTenantScopeAfterTheLookup() {

        givenKeyModel();
        given(tenantBinder.bind(TENANT)).willReturn(scope);
        given(port.findByBusinessKey(KEY)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(PAYLOAD);

        dispatcher().onLookup(new LookupRequest(ENTITY, PAYLOAD, TENANT));

        then(scope).should().close();
    }

    @Test
    void shouldRefuseRequestThatNamesNoKey() {

        given(serializer.deserialize("{}", Map.class)).willReturn(Map.of());

        assertThatThrownBy(() -> dispatcher().onLookup(new LookupRequest(ENTITY, "{}", TENANT)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCopyOnlyTheCorrelationIdOntoTheReply() {

        givenKeyModel();
        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(KEY)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(PAYLOAD);
        final Message<LookupRequest> request = MessageBuilder.withPayload(new LookupRequest(ENTITY, PAYLOAD, TENANT))
            .setHeader(MessageLookupDispatcher.CORRELATION_ID, "c-1")
            .setHeader(REPLY_TO, "somewhere-else")
            .build();

        final Message<LookupReply> reply = dispatcher().function().apply(request);

        // No header of the request chooses where the answer goes.
        assertThat(reply.getHeaders()).containsEntry(MessageLookupDispatcher.CORRELATION_ID, "c-1")
            .doesNotContainKey(REPLY_TO);
    }

    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private void givenKeyModel() {

        given(serializer.deserialize(PAYLOAD, (Class) Map.class)).willReturn(Map.of(REFERENCE, KEY));
    }

    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private MessageLookupDispatcher<String, Map<String, String>> dispatcher() {

        return new MessageLookupDispatcher<>(serializer, (Class) Map.class, model -> model.get(REFERENCE), ENTITY, port,
            tenantBinder);
    }
}
