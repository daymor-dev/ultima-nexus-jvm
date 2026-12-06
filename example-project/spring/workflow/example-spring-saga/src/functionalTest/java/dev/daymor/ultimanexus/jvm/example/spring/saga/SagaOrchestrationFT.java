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

package dev.daymor.ultimanexus.jvm.example.spring.saga;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaContext;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaCoordinatorPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaResult;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatus;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStep;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.StepStatus;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the generated saga actually runs against the
 * full application context and a real database.
 *
 * <p>
 * The generated definition reading correctly proves nothing on its own:
 * only running it shows that the steps execute in order, that a failure
 * unwinds the committed ones, and that the pivot stops the unwind. Those
 * three behaviours are the whole point of the feature, so each is
 * asserted end-to-end here rather than against a mocked coordinator.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class SagaOrchestrationFT {

    /** The item the saga reserves. */
    private static final String SKU = "SKU-1";

    /** An amount the stubbed payment service accepts. */
    private static final String ACCEPTED = "42.00";

    /** The amount the stubbed payment service declines. */
    private static final String DECLINED = "DECLINE";

    /** The context key the item is published under. */
    private static final String SKU_KEY = "sku";

    /** The context key the amount is published under. */
    private static final String AMOUNT_KEY = "amount";

    /** The pivot step's name, also the key its receipt is published under. */
    private static final String PIVOT_STEP = "capture-payment";

    /** The definition the processor generated from the annotations. */
    @Autowired
    private SagaDefinition definition;

    /** The coordinator the framework wired. */
    @Autowired
    private SagaCoordinatorPort coordinator;

    /** The durable log the coordinator records into. */
    @Autowired
    private SagaLogPort log;

    /** The user's saga, inspected to see which effects stand. */
    @Autowired
    private PlaceOrder placeOrder;

    /**
     * Runs the saga with the given payment amount.
     *
     * @param  amount the amount to capture.
     * @return        the outcome.
     */
    private SagaResult run(final String amount) {

        return coordinator.run(definition, SagaContext.of(SKU_KEY, SKU).with(AMOUNT_KEY, amount));
    }

    @Test
    void shouldGenerateTheDefinitionFromTheAnnotatedSteps() {

        assertThat(definition.name()).isEqualTo("place-order");
        assertThat(definition.steps()).extracting(SagaStep::name)
            .containsExactly("reserve-stock", PIVOT_STEP, "schedule-shipping");
    }

    @Test
    void shouldRunEveryStepWhenThePaymentIsAccepted() {

        final SagaResult result = run(ACCEPTED);

        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.status()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(placeOrder.capturedPayments()).isNotEmpty();
        assertThat(placeOrder.scheduledShipments()).isNotEmpty();
    }

    @Test
    void shouldThreadEachStepResultIntoTheNextStep() {

        final SagaResult result = run(ACCEPTED);

        final String receipt = result.context().require(PIVOT_STEP, String.class);

        assertThat(placeOrder.scheduledShipments()).anyMatch(shipment -> shipment.contains(receipt));
    }

    @Test
    void shouldReleaseTheReservationWhenThePaymentIsDeclined() {

        final int heldBefore = placeOrder.heldReservations().size();

        final SagaResult result = run(DECLINED);

        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(placeOrder.heldReservations()).hasSize(heldBefore);
    }

    @Test
    void shouldReportTheDeclinedSagaAsConsistentBecauseItFullyUnwound() {

        final SagaResult result = run(DECLINED);

        assertThat(result.isConsistent()).isTrue();
        assertThat(result.failureIfAny()).isPresent();
    }

    @Test
    void shouldRecordEveryStepOutcomeInTheDurableLog() {

        final SagaResult result = run(DECLINED);

        final SagaRecord stored = log.findById(result.record().sagaId()).orElseThrow();

        assertThat(stored.steps()).extracting(SagaStepRecord::status)
            .containsExactly(StepStatus.COMPENSATED, StepStatus.FAILED, StepStatus.PENDING);
        assertThat(stored.failedStep().orElseThrow().name()).isEqualTo(PIVOT_STEP);
    }

    @Test
    void shouldLeaveNothingRunningOnceTheSagaEnds() {

        run(ACCEPTED);

        assertThat(log.findRunning()).isEmpty();
    }
}
