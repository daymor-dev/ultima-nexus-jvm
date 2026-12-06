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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.support.MessageBuilder;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.BulkDispatchPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.BulkMessageException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link ReactiveBulkCommandDispatcher}: what a bulk message asks of the use case, and how a failed
 * batch is delivered.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveBulkCommandDispatcherTest {

    /** The resolved per-entity bulk limits passed to the ports. */
    private static final BulkLimits LIMITS = BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);

    /** The identifiers the delete-all message names. */
    private static final List<UUID> IDS = List.of(UUID.fromString("00000000-0000-0000-0000-000000000001"),
        UUID.fromString("00000000-0000-0000-0000-000000000002"));

    /** The label recorded by the replace check. */
    private static final String REPLACE = "replace";

    /** The entity type the messages carry. */
    private static final String ENTITY_TYPE = "NoteEntity";

    /** The refusal text of a rejected item. */
    private static final String REFUSED = "refused";

    /** Inbound mapper rebuilding the item list from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save-all use case. */
    @Mock
    private ReactiveInputPortSaveAll<UUID, NoteModel> saveAllPort;

    /** The update-all use case. */
    @Mock
    private ReactiveInputPortUpdateAll<UUID, NoteModel> updateAllPort;

    /** The delete-all use case. */
    @Mock
    private ReactiveInputPortDeleteAllById<UUID> deleteAllPort;

    @Test
    void shouldSaveTheBatchAllOrNothingWithTheLimitsWhenDeliveryIsAtomic() {

        final EventMessage message = message(EventType.CREATED);
        final List<NoteModel> items = List.of(new NoteModel(null), new NoteModel(null));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS))
            .willReturn(publisher(result(2, 0)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, CommandWriteCheck.none()).onSaveAll(message))
            .verifyComplete();

        then(saveAllPort).should().saveAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS);
    }

    @Test
    void shouldSaveTheBatchPartiallyWhenDeliveryIsBestEffort() {

        final EventMessage message = message(EventType.CREATED);
        final List<NoteModel> items = List.of(new NoteModel(null));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, BulkStrategy.PARTIAL), LIMITS))
            .willReturn(publisher(result(1, 0)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.BEST_EFFORT, CommandWriteCheck.none()).onSaveAll(message))
            .verifyComplete();

        then(saveAllPort).should().saveAll(BulkRequest.of(items, BulkStrategy.PARTIAL), LIMITS);
    }

    @Test
    void shouldErrorWithTheTypedExceptionWhenAtomicBatchHasFailedItem() {

        final EventMessage message = message(EventType.CREATED);
        final List<NoteModel> items = List.of(new NoteModel(null), new NoteModel(null));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(saveAllPort.saveAll(any(), any())).willReturn(publisher(result(1, 1)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, CommandWriteCheck.none()).onSaveAll(message))
            .expectError(BulkMessageException.class)
            .verify();
    }

    @Test
    void shouldCompleteWhenBestEffortBatchHasFailedItem() {

        final EventMessage message = message(EventType.CREATED);
        given(mapper.toModels(message, NoteModel.class)).willReturn(List.of(new NoteModel(null)));
        given(saveAllPort.saveAll(any(), any())).willReturn(publisher(result(1, 1)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.BEST_EFFORT, CommandWriteCheck.none()).onSaveAll(message))
            .verifyComplete();
    }

    @Test
    void shouldRefuseTheWholeBatchBeforeWritingWhenAnItemFailsTheCreateCheck() {

        final EventMessage message = message(EventType.CREATED);
        given(mapper.toModels(message, NoteModel.class)).willReturn(List.of(new NoteModel(null)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.BEST_EFFORT, refusingChecks()).onSaveAll(message))
            .expectErrorMessage(REFUSED)
            .verify();

        then(saveAllPort).should(never()).saveAll(any(), any());
    }

    @Test
    void shouldUpdateTheBatchAfterTheReplaceCheck() {

        final EventMessage message = message(EventType.UPDATED);
        final List<NoteModel> items = List.of(new NoteModel(IDS.get(0)));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(updateAllPort.updateAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS))
            .willReturn(publisher(result(1, 0)));
        final List<String> checked = new ArrayList<>();

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, recordingChecks(checked)).onUpdateAll(message))
            .verifyComplete();

        assertThat(checked).as("each item passes the replace check, not the create check").containsExactly(REPLACE);
    }

    @Test
    void shouldRefuseTheUpdateBatchWhenAnItemFailsTheReplaceCheck() {

        final EventMessage message = message(EventType.UPDATED);
        given(mapper.toModels(message, NoteModel.class)).willReturn(List.of(new NoteModel(IDS.get(0))));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, refusingChecks()).onUpdateAll(message))
            .expectErrorMessage(REFUSED)
            .verify();

        then(updateAllPort).should(never()).updateAll(any(), any());
    }

    @Test
    void shouldDeleteTheBatchByTheParsedIds() {

        final EventMessage message = message(EventType.DELETED);
        given(mapper.toModels(message, String.class)).willReturn(List.of(IDS.get(0).toString(), IDS.get(1).toString()));
        given(deleteAllPort.deleteAllById(IDS, LIMITS)).willReturn(publisher(result(2, 0)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, CommandWriteCheck.none()).onDeleteAll(message))
            .verifyComplete();

        then(deleteAllPort).should().deleteAllById(IDS, LIMITS);
    }

    @Test
    void shouldErrorTheMonoWhenTheBindingDoesNotCarryTheOperation() {

        final ReactiveBulkCommandDispatcher<UUID,
            NoteModel> dispatcher = new ReactiveBulkCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
                new ReactiveBulkPorts<>(saveAllPort, null, null),
                new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC), acting(), CommandWriteCheck.none());

        StepVerifier.create(dispatcher.onDeleteAll(message(EventType.DELETED)))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("deleteAllById"))
            .verify();
    }

    @Test
    void shouldKeepConsumingAfterRefusingOneBulkMessage() {

        final EventMessage refused = message(EventType.CREATED);
        final EventMessage admitted
            = new EventMessage(EventType.CREATED, ENTITY_TYPE, "", "other", Instant.parse("2026-02-03T10:15:31Z"));
        final List<NoteModel> items = List.of(new NoteModel(null));
        given(mapper.toModels(refused, NoteModel.class)).willThrow(new IllegalArgumentException(REFUSED));
        given(mapper.toModels(admitted, NoteModel.class)).willReturn(items);
        given(saveAllPort.saveAll(any(), any())).willReturn(publisher(result(1, 0)));

        StepVerifier.create(dispatcher(BulkDeliverySemantic.ATOMIC, CommandWriteCheck.none()).saveAllFunction()
            .apply(
                Flux.just(MessageBuilder.withPayload(refused).build(), MessageBuilder.withPayload(admitted).build())))
            .verifyComplete();

        then(saveAllPort).should().saveAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS);
    }

    private ReactiveBulkCommandDispatcher<UUID, NoteModel> dispatcher(
        final BulkDeliverySemantic semantic, final CommandWriteCheck<NoteModel> checks) {

        return new ReactiveBulkCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
            new ReactiveBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort),
            new BulkDispatchPolicy(LIMITS, semantic), acting(), checks);
    }

    private static ReactiveInboundActing acting() {

        return new ReactiveInboundActing(InboundTenantBinder.noop(), ReactiveInboundPrincipalBinder.noop(),
            MessagingPrincipal.anonymous());
    }

    private static CommandWriteCheck<NoteModel> refusingChecks() {

        return new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final NoteModel model) {

                throw new IllegalStateException(REFUSED);
            }

            @Override
            public void checkReplace(final NoteModel model) {

                throw new IllegalStateException(REFUSED);
            }

            @Override
            public void checkPatch(final NoteModel model) {

                throw new IllegalStateException(REFUSED);
            }
        };
    }

    private static CommandWriteCheck<NoteModel> recordingChecks(final List<String> checked) {

        return new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final NoteModel model) {

                checked.add("create");
            }

            @Override
            public void checkReplace(final NoteModel model) {

                checked.add(REPLACE);
            }

            @Override
            public void checkPatch(final NoteModel model) {

                checked.add("patch");
            }
        };
    }

    private static <T> Flow.Publisher<BulkResult<T>> publisher(final BulkResult<T> result) {

        return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(result));
    }

    private static <T> BulkResult<T> result(final int successes, final int failures) {

        return new BulkResult<>(List.of(), successes, failures, successes, null);
    }

    private static EventMessage message(final EventType type) {

        return new EventMessage(type, ENTITY_TYPE, "", "payload", Instant.parse("2026-02-03T10:15:30Z"));
    }

    private record NoteModel(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return String.valueOf(id).compareTo(String.valueOf(other.getId()));
        }
    }
}
