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

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

/**
 * Proves a bulk payroll command over the broker is held to the same
 * restricted-field rules as a single one: the consumer principal holding
 * {@code PAYROLL} stores every item, and one item leaving the required salary
 * out refuses the whole batch.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=payrollSaveAll")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@ActiveProfiles("test")
class PayrollMessagingBulkRestrictedFieldFT {

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** How long a refused batch is watched for a row that must never appear. */
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(3);

    /** The rows a fully accepted two-item batch stores. */
    private static final int BATCH_SIZE = 2;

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
    void shouldStoreEveryItemWhenTheConsumerHoldsPayroll() {

        PayrollWrites.saveAllOverBroker(input, PayrollWrites.WITH_SALARY, PayrollWrites.WITH_SALARY);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(PayrollWrites.salaries(dataSource)).hasSize(BATCH_SIZE));
    }

    // Whether a refused batch is rethrown to the sender or routed to the error channel is the
    // binder's delivery policy, not the framework's; what this proves is the outcome -- no row at all.
    @Test
    void shouldStoreNothingWhenOneItemLeavesTheSalaryOut() {

        final Throwable delivery = catchThrowable(
            () -> PayrollWrites.saveAllOverBroker(input, PayrollWrites.WITH_SALARY, PayrollWrites.WITHOUT_SALARY));

        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(PayrollWrites.salaries(dataSource)).as("refusal %s", delivery).isEmpty());
    }
}
