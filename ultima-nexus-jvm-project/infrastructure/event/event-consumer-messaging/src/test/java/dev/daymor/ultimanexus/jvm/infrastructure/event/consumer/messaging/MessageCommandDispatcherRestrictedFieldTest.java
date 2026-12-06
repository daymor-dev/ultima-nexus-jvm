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
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.security.CommandFieldAccess;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests proving {@link MessageCommandDispatcher} writes a restricted field
 * only as a consumer principal holding its role, and reports a missing required
 * one before anything is written.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class MessageCommandDispatcherRestrictedFieldTest {

    /** The restricted field. */
    private static final String SALARY_FIELD = "salary";

    /** The role admitted to write the restricted field. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** The id the update and patch messages target. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The salary carried by a privileged write. */
    private static final BigDecimal SALARY = new BigDecimal("50000");

    /** The employee the sample payrolls name. */
    private static final String EMPLOYEE = "Jane";

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save use case. */
    @Mock
    private InputPortSave<UUID, PayrollModel> savePort;

    /** The update use case. */
    @Mock
    private InputPortUpdateById<UUID, PayrollModel> updatePort;

    /** The patch use case. */
    @Mock
    private InputPortApplyPatchById<UUID, PayrollModel> patchPort;

    /** The per-entity patch applier. */
    @Mock
    private PatchApplier<PayrollModel> patchApplier;

    @Test
    void shouldSaveRestrictedFieldWhenConsumerPrincipalHoldsItsRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);

        dispatcherActingAs(Set.of(PAYROLL_ROLE)).onSave(message);

        then(savePort).should().save(payroll);
    }

    @Test
    void shouldRefuseSaveAndWriteNothingWhenConsumerPrincipalLacksTheRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);
        final MessageCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onSave(message)).isInstanceOf(RestrictedFieldWriteException.class)
            .hasMessageContaining(SALARY_FIELD);
        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldReportMissingRequiredFieldAndWriteNothingWhenCreateOmitsIt() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, null);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);
        final MessageCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of(PAYROLL_ROLE));

        assertThatThrownBy(() -> dispatcher.onSave(message)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(SALARY_FIELD);
        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldUpdateWhenReplacementLeavesOutTheRestrictedField() {

        final PayrollModel payroll = new PayrollModel(ID, EMPLOYEE, null);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);

        dispatcherActingAs(Set.of()).onUpdate(message);

        then(updatePort).should().updateById(ID, payroll);
    }

    @Test
    void shouldRefuseUpdateAndWriteNothingWhenItSuppliesTheFieldWithoutTheRole() {

        final PayrollModel payroll = new PayrollModel(ID, EMPLOYEE, SALARY);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);
        final MessageCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onUpdate(message)).isInstanceOf(RestrictedFieldWriteException.class);
        then(updatePort).should(never()).updateById(any(), any());
    }

    @Test
    void shouldRefusePatchAndWriteNothingWhenItSuppliesTheFieldWithoutTheRole() {

        final PayrollModel partial = new PayrollModel(ID, null, SALARY);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, PayrollModel.class)).willReturn(partial);
        final MessageCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onPatch(message)).isInstanceOf(RestrictedFieldWriteException.class);
        then(patchPort).should(never()).applyPatchById(any(), any(), any());
    }

    private MessageCommandDispatcher<UUID, PayrollModel> dispatcherActingAs(final Set<String> roles) {

        final CommandFieldAccess<PayrollModel> access = new CommandFieldAccess<>(
            RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY_FIELD, Set.of(PAYROLL_ROLE), true))),
            MessageCommandDispatcherRestrictedFieldTest::salaryOf, roles);
        return new MessageCommandDispatcher<>(mapper, PayrollModel.class, UUID::fromString,
            new WritePorts<>(savePort, updatePort, null, null, patchPort),
            new PatchBinding<>(patchApplier, PayrollModel.class), InboundTenantBinder.noop(), access);
    }

    private static EventMessage message(final EventType type, final String entityId) {

        return new EventMessage(type, "PayrollEntity", entityId, "payload", WHEN);
    }

    private static @Nullable Object salaryOf(final PayrollModel model, final String field) {

        if (SALARY_FIELD.equals(field)) {

            return model.salary();
        }
        return null;
    }

    private record PayrollModel(@Nullable UUID id, @Nullable String employeeName, @Nullable BigDecimal salary)
        implements Identifiable<UUID> {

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
