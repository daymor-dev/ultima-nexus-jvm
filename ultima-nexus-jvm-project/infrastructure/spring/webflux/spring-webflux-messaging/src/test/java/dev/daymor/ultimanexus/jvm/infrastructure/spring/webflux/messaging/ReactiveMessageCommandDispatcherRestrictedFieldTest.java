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
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.CommandFieldAccess;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests proving {@link ReactiveMessageCommandDispatcher} writes a
 * restricted field only as a consumer principal holding its role, erroring the
 * message's {@code Mono} otherwise with nothing written.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveMessageCommandDispatcherRestrictedFieldTest {

    /** The restricted field. */
    private static final String SALARY_FIELD = "salary";

    /** The role admitted to write the restricted field. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The salary carried by a privileged write. */
    private static final BigDecimal SALARY = new BigDecimal("50000");

    /** The employee the sample payrolls name. */
    private static final String EMPLOYEE = "Jane";

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The reactive save use case. */
    @Mock
    private ReactiveInputPortSave<UUID, PayrollModel> savePort;

    @Test
    void shouldSaveRestrictedFieldWhenConsumerPrincipalHoldsItsRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        final EventMessage message = createMessage();
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);
        given(savePort.save(payroll)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(payroll)));

        StepVerifier.create(dispatcherActingAs(Set.of(PAYROLL_ROLE)).onSave(message)).verifyComplete();

        then(savePort).should().save(payroll);
    }

    @Test
    void shouldErrorAndWriteNothingWhenConsumerPrincipalLacksTheRole() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, SALARY);
        final EventMessage message = createMessage();
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);

        StepVerifier.create(dispatcherActingAs(Set.of()).onSave(message))
            .verifyError(RestrictedFieldWriteException.class);

        then(savePort).should(never()).save(any());
    }

    @Test
    void shouldErrorAndWriteNothingWhenCreateOmitsRequiredRestrictedField() {

        final PayrollModel payroll = new PayrollModel(null, EMPLOYEE, null);
        final EventMessage message = createMessage();
        given(mapper.toModel(message, PayrollModel.class)).willReturn(payroll);

        StepVerifier.create(dispatcherActingAs(Set.of(PAYROLL_ROLE)).onSave(message))
            .verifyError(InvalidInputException.class);

        then(savePort).should(never()).save(any());
    }

    private ReactiveMessageCommandDispatcher<UUID, PayrollModel> dispatcherActingAs(final Set<String> roles) {

        final CommandFieldAccess<PayrollModel> access = new CommandFieldAccess<>(
            RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY_FIELD, Set.of(PAYROLL_ROLE), true))),
            ReactiveMessageCommandDispatcherRestrictedFieldTest::salaryOf, roles);
        return new ReactiveMessageCommandDispatcher<>(mapper, PayrollModel.class, UUID::fromString,
            new ReactiveWritePorts<>(savePort, null, null), new ReactiveInboundActing(InboundTenantBinder.noop(),
                ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()),
            access);
    }

    private static EventMessage createMessage() {

        return new EventMessage(EventType.CREATED, "PayrollEntity", "", "payload",
            Instant.parse("2026-02-03T10:15:30Z"));
    }

    private static @Nullable Object salaryOf(final PayrollModel model, final String field) {

        if (SALARY_FIELD.equals(field)) {

            return model.salary();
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
