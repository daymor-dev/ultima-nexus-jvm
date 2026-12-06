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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.CommandFieldAccess;
import dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests proving {@link CliCommandDispatcher} writes a restricted field only
 * as a command-line principal holding its role, and reports a missing required
 * one before anything is written.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class CliCommandDispatcherRestrictedFieldTest {

    /** The restricted field. */
    private static final String SALARY_FIELD = "salary";

    /** The role admitted to write the restricted field. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The field an operator without ADMIN reads masked. */
    private static final String NAME_FIELD = "employeeName";

    /** The role reading the masked field in full. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** A value that is the mask of the masked field. */
    private static final String MASKED_TAX_ID = "***6789";

    /** The JSON body the commands carry; the mocked serializer decides what it holds. */
    private static final String BODY = "{\"employeeName\":\"Jane\"}";

    /** The id an update targets. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The salary carried by a privileged write. */
    private static final BigDecimal SALARY = new BigDecimal("50000");

    /** The employee the sample payrolls name. */
    private static final String EMPLOYEE = "Jane";

    /** The serializer rebuilding the model from the body. */
    @Mock
    private BaseSerializer<String> serializer;

    /** The save use case. */
    @Mock
    private InputPortSave<UUID, PayrollModel> savePort;

    /** The update use case. */
    @Mock
    private InputPortUpdateById<UUID, PayrollModel> updatePort;

    @Test
    void shouldSaveRestrictedFieldWhenOperatorHoldsItsRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);

        dispatcherActingAs(Set.of(PAYROLL_ROLE)).onSave(BODY, null);

        then(savePort).should().save(payroll);
    }

    @Test
    void shouldRefuseSaveAndWriteNothingWhenOperatorLacksTheRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);
        final CliCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onSave(BODY, null)).isInstanceOf(RestrictedFieldWriteException.class)
            .hasMessageContaining(SALARY_FIELD);
        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldReportMissingRequiredFieldAndWriteNothingWhenCreateOmitsIt() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, null);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);
        final CliCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of(PAYROLL_ROLE));

        assertThatThrownBy(() -> dispatcher.onSave(BODY, null)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(SALARY_FIELD);
        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldUpdateWhenReplacementLeavesOutTheRestrictedField() {

        final PayrollModel payroll = new PayrollModel(ID, EMPLOYEE, null);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);

        dispatcherActingAs(Set.of()).onUpdate(ID.toString(), BODY, null);

        then(updatePort).should().updateById(ID, payroll);
    }

    @Test
    void shouldRefuseUpdateAndWriteNothingWhenItSuppliesTheFieldWithoutTheRole() {

        final PayrollModel payroll = new PayrollModel(ID, EMPLOYEE, SALARY);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);
        final CliCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of());

        assertThatThrownBy(() -> dispatcher.onUpdate(ID.toString(), BODY, null))
            .isInstanceOf(RestrictedFieldWriteException.class);
        then(updatePort).should(never()).updateById(any(), any());
    }

    @Test
    void shouldRefuseSaveAndWriteNothingWhenItCarriesTheMaskTheOperatorReads() {

        final PayrollModel payroll = new PayrollModel(null, MASKED_TAX_ID, SALARY);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);
        final CliCommandDispatcher<UUID, PayrollModel> dispatcher = dispatcherActingAs(Set.of(PAYROLL_ROLE));

        assertThatThrownBy(() -> dispatcher.onSave(BODY, null)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(NAME_FIELD);
        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldSaveTheValueWhenTheOperatorReadsTheFieldInFull() {

        final PayrollModel payroll = new PayrollModel(null, MASKED_TAX_ID, SALARY);
        given(serializer.deserialize(BODY, PayrollModel.class)).willReturn(payroll);

        dispatcherActingAs(Set.of(PAYROLL_ROLE, ADMIN_ROLE)).onSave(BODY, null);

        then(savePort).should().save(payroll);
    }

    private CliCommandDispatcher<UUID, PayrollModel> dispatcherActingAs(final Set<String> roles) {

        final CommandFieldAccess<PayrollModel> access = new CommandFieldAccess<>(
            RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY_FIELD, Set.of(PAYROLL_ROLE), true)),
                List.of(new MaskedReadWrite(NAME_FIELD, Set.of(ADMIN_ROLE), MaskStrategy.LAST_FOUR))),
            CliCommandDispatcherRestrictedFieldTest::salaryOf, roles);
        return new CliCommandDispatcher<>(serializer, PayrollModel.class, UUID::fromString,
            new CliWritePorts<>(savePort, updatePort, null, null, null), null, InboundTenantBinder.noop(), access);
    }

    private static @Nullable Object salaryOf(final PayrollModel model, final String field) {

        if (SALARY_FIELD.equals(field)) {

            return model.salary();
        }

        if (NAME_FIELD.equals(field)) {

            return model.employeeName();
        }
        return null;
    }

    private record PayrollModel(@Nullable UUID id, String employeeName, @Nullable BigDecimal salary)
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
