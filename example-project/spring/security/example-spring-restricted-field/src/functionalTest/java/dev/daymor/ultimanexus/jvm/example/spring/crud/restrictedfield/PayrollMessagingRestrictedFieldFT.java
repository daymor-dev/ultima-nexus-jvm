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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import java.time.Duration;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

/**
 * Proves a broker message writes the restricted {@code salary} as the
 * consumers' configured principal, who holds {@code PAYROLL}.
 *
 * <p>
 * The refusal half, the same message to consumers acting for a principal
 * without the role, is {@link PayrollMessagingWithoutRoleFT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=payrollSave")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@ActiveProfiles("test")
class PayrollMessagingRestrictedFieldFT {

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** How long a refused message is watched for a row that must never appear. */
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(3);

    /** What a delivery failure, if the binder reports one, stands for. */
    private static final String REFUSAL = "a delivery failure, if the binder reports one, is the refusal";

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearPayrolls() {

        PayrollWrites.clear(dataSource);
    }

    @Test
    void shouldCreatePayrollWithTheSalaryWhenTheConsumerHoldsPayroll() {

        PayrollWrites.saveOverBroker(input, PayrollWrites.WITH_SALARY);

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(PayrollWrites.salaries(dataSource)).singleElement()
                .satisfies(salary -> assertThat(salary).isEqualByComparingTo(PayrollWrites.SALARY)));
    }

    // Whether a failed command is rethrown to the sender or routed to the error channel is the
    // binder's delivery policy, not the framework's; what this proves is the outcome -- no row.
    @Test
    void shouldWriteNothingWhenCreateLeavesTheSalaryOut() {

        final Throwable delivery
            = catchThrowable(() -> PayrollWrites.saveOverBroker(input, PayrollWrites.WITHOUT_SALARY));

        assertThat(delivery).as(REFUSAL)
            .satisfiesAnyOf(failure -> assertThat(failure).isNull(),
                failure -> assertThat(failure).hasRootCauseInstanceOf(InvalidInputException.class));

        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(PayrollWrites.salaries(dataSource)).isEmpty());
    }

    @Test
    void shouldWriteNothingWhenCreateCarriesTheMaskTheConsumerReads() {

        final Throwable delivery
            = catchThrowable(() -> PayrollWrites.saveOverBroker(input, PayrollWrites.WITH_MASKED_TAX_ID));

        assertThat(delivery).as(REFUSAL)
            .satisfiesAnyOf(failure -> assertThat(failure).isNull(),
                failure -> assertThat(failure).hasRootCauseInstanceOf(InvalidInputException.class));

        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(PayrollWrites.rows(dataSource)).isZero());
    }
}
