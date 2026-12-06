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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import dev.daymor.ultimanexus.jvm.application.contract.security.CommandFieldAccess;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests proving {@link BulkCommandDispatcher} checks every item's
 * restricted fields as the consumer principal before anything is written, and
 * that one refused item refuses the whole batch.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class BulkCommandDispatcherRestrictedFieldTest {

    /** The restricted field. */
    private static final String SALARY_FIELD = "salary";

    /** The role admitted to write the restricted field. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** The id the replaced items carry. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The salary carried by a privileged write. */
    private static final BigDecimal SALARY = new BigDecimal("50000");

    /** The resolved per-entity bulk limits passed to the ports. */
    private static final BulkLimits LIMITS = BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);

    /** Inbound mapper rebuilding the item list from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save-all use case. */
    @Mock
    private InputPortSaveAll<UUID, PayrollModel> saveAllPort;

    /** The update-all use case. */
    @Mock
    private InputPortUpdateAll<UUID, PayrollModel> updateAllPort;

    @Test
    void shouldSaveEveryItemWhenConsumerPrincipalHoldsTheRole() {

        final List<PayrollModel> items = List.of(new PayrollModel(null, SALARY), new PayrollModel(null, SALARY));
        final EventMessage message = message();
        given(mapper.toModels(message, PayrollModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS))
            .willReturn(new BulkResult<>(List.of(), 2, 0, 2, null));

        dispatcherActingAs(Set.of(PAYROLL_ROLE)).onSaveAll(message);

        then(saveAllPort).should().saveAll(BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS);
    }

    @Test
    void shouldRefuseTheWholeBatchWhenItemsSupplyTheFieldWithoutTheRole() {

        final List<PayrollModel> items = List.of(new PayrollModel(null, SALARY), new PayrollModel(null, SALARY));
        final EventMessage message = message();
        given(mapper.toModels(message, PayrollModel.class)).willReturn(items);
        final BulkCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onSaveAll(message)).isInstanceOf(RestrictedFieldWriteException.class);
        then(saveAllPort).should(never()).saveAll(any(), any());
    }

    @Test
    void shouldRefuseTheWholeBatchWhenOneCreatedItemOmitsTheRequiredField() {

        final List<PayrollModel> items = List.of(new PayrollModel(null, SALARY), new PayrollModel(null, null));
        final EventMessage message = message();
        given(mapper.toModels(message, PayrollModel.class)).willReturn(items);
        final BulkCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of(PAYROLL_ROLE));

        assertThatThrownBy(() -> dispatcher.onSaveAll(message)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(SALARY_FIELD);
        then(saveAllPort).should(never()).saveAll(any(), any());
    }

    @Test
    void shouldRefuseTheWholeBestEffortBatchWhenOneReplacementSuppliesTheFieldWithoutTheRole() {

        final List<PayrollModel> items = List.of(new PayrollModel(ID, null), new PayrollModel(ID, SALARY));
        final EventMessage message = message();
        given(mapper.toModels(message, PayrollModel.class)).willReturn(items);
        final BulkCommandDispatcher<UUID, PayrollModel> dispatcher
            = dispatcher(Set.of(), BulkDeliverySemantic.BEST_EFFORT);

        assertThatThrownBy(() -> dispatcher.onUpdateAll(message)).isInstanceOf(RestrictedFieldWriteException.class);
        then(updateAllPort).should(never()).updateAll(any(), any());
    }

    private BulkCommandDispatcher<UUID, PayrollModel> dispatcherActingAs(final Set<String> roles) {

        return dispatcher(roles, BulkDeliverySemantic.ATOMIC);
    }

    private BulkCommandDispatcher<UUID, PayrollModel> dispatcher(
        final Set<String> roles, final BulkDeliverySemantic semantic) {

        final CommandFieldAccess<PayrollModel> access = new CommandFieldAccess<>(
            RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY_FIELD, Set.of(PAYROLL_ROLE), true))),
            BulkCommandDispatcherRestrictedFieldTest::salaryOf, roles);
        return new BulkCommandDispatcher<>(mapper, PayrollModel.class, UUID::fromString,
            new BulkPorts<>(saveAllPort, updateAllPort, null), new BulkDispatchPolicy(LIMITS, semantic),
            InboundTenantBinder.noop(), access);
    }

    private static EventMessage message() {

        return new EventMessage(EventType.CREATED, "PayrollEntity", "", "[payload]", WHEN);
    }

    private static @Nullable Object salaryOf(final PayrollModel model, final String field) {

        if (SALARY_FIELD.equals(field)) {

            return model.salary();
        }
        return null;
    }

    private record PayrollModel(@Nullable UUID id, @Nullable BigDecimal salary) implements Identifiable<UUID> {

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
