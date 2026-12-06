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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntFunction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class SpringBulkTransactionExecutorTest {

    /** Item count used across the executor tests. */
    private static final int THREE_ITEMS = 3;

    /** Index of the item the per-item closure rejects. */
    private static final int FAIL_AT = 1;

    /** HTTP 400 status used by the test failed-outcome factory. */
    private static final int BAD_REQUEST = 400;

    /** Prefix for the synthetic row payloads. */
    private static final String ROW_PREFIX = "row-";

    /** Mock transaction manager every strategy demarcates against. */
    @Mock
    private PlatformTransactionManager transactionManager;

    /** The executor under test, re-created per test against the mock manager. */
    private SpringBulkTransactionExecutor executor;

    @BeforeEach
    void createExecutor() {

        executor = new SpringBulkTransactionExecutor(transactionManager);
    }

    @Test
    void shouldRunVerificationInOneReadOnlyTransactionWhenRequestIsChecked() {

        final SimpleTransactionStatus status = new SimpleTransactionStatus();
        final List<Integer> ran = new ArrayList<>();
        given(transactionManager.getTransaction(argThat(TransactionDefinition::isReadOnly))).willReturn(status);

        executor.verify(() -> ran.add(THREE_ITEMS));

        assertThat(ran).containsExactly(THREE_ITEMS);
        then(transactionManager).should().commit(status);
    }

    @Test
    void shouldPropagateRefusalWhenVerificationRejectsRequest() {

        final SimpleTransactionStatus status = new SimpleTransactionStatus();
        given(transactionManager.getTransaction(any(TransactionDefinition.class))).willReturn(status);

        assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> executor.verify(() -> {

            throw new InvalidInputException("refused");
        }));
        then(transactionManager).should().rollback(status);
    }

    @Test
    void shouldRunEveryItemInOneTransactionForAllOrNothing() {

        final SimpleTransactionStatus status = new SimpleTransactionStatus();
        given(transactionManager.getTransaction(any(TransactionDefinition.class))).willReturn(status);

        final List<BulkItemOutcome<String>> outcomes = executor.execute(BulkStrategy.ALL_OR_NOTHING, THREE_ITEMS,
            index -> BulkItemOutcome.success(index, null, BulkItemStatus.CREATED, ROW_PREFIX + index), failedOutcome(),
            skippedOutcome());

        assertThat(outcomes).hasSize(THREE_ITEMS)
            .extracting(BulkItemOutcome::status)
            .containsOnly(BulkItemStatus.CREATED);
        then(transactionManager).should().getTransaction(any());
        then(transactionManager).should().commit(status);
        assertThat(status.isRollbackOnly()).isFalse();
    }

    @Test
    void shouldMarkTransactionRollbackOnlyAndSkipSiblingsWhenAllOrNothingItemFails() {

        final SimpleTransactionStatus status = new SimpleTransactionStatus();
        given(transactionManager.getTransaction(any(TransactionDefinition.class))).willReturn(status);

        final List<BulkItemOutcome<String>> outcomes = executor.execute(BulkStrategy.ALL_OR_NOTHING, THREE_ITEMS,
            this::failingPerItemWork, failedOutcome(), skippedOutcome());

        assertThat(outcomes).hasSize(THREE_ITEMS);
        assertThat(outcomes.get(0).status()).isEqualTo(BulkItemStatus.SKIPPED);
        assertThat(outcomes.get(FAIL_AT).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(outcomes.get(2).status()).isEqualTo(BulkItemStatus.SKIPPED);
        assertThat(status.isRollbackOnly()).isTrue();
    }

    @Test
    void shouldGiveEachItemItsOwnTransactionForPartial() {

        given(transactionManager.getTransaction(any(TransactionDefinition.class)))
            .willReturn(new SimpleTransactionStatus());

        final List<BulkItemOutcome<String>> outcomes = executor.execute(BulkStrategy.PARTIAL, THREE_ITEMS,
            this::failingPerItemWork, failedOutcome(), skippedOutcome());

        assertThat(outcomes.get(0).status()).isEqualTo(BulkItemStatus.CREATED);
        assertThat(outcomes.get(FAIL_AT).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(outcomes.get(2).status()).isEqualTo(BulkItemStatus.CREATED);
        then(transactionManager).should(times(THREE_ITEMS)).getTransaction(any());
    }

    @Test
    void shouldRecordItemAsFailedWhenItsDeferredFlushHitsConstraintUnderPartial() {

        final Runnable flushTarget = mock(Runnable.class);
        given(transactionManager.getTransaction(any(TransactionDefinition.class)))
            .willReturn(new SimpleTransactionStatus());
        willThrow(new DataIntegrityViolationException("constraint violation")).willDoNothing().given(flushTarget).run();
        final SpringBulkTransactionExecutor flushingExecutor
            = new SpringBulkTransactionExecutor(transactionManager, flushTarget);

        final List<BulkItemOutcome<String>> outcomes = flushingExecutor.execute(BulkStrategy.PARTIAL, 2,
            index -> BulkItemOutcome.success(index, null, BulkItemStatus.CREATED, ROW_PREFIX + index), failedOutcome(),
            skippedOutcome());

        assertThat(outcomes.get(0).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(outcomes.get(1).status()).isEqualTo(BulkItemStatus.CREATED);
        then(flushTarget).should(times(2)).run();
    }

    @Test
    void shouldSavepointEachItemForBestEffort() {

        final TransactionStatus status = mock(TransactionStatus.class);
        given(transactionManager.getTransaction(any(TransactionDefinition.class))).willReturn(status);
        given(status.createSavepoint()).willReturn(new Object());

        final List<BulkItemOutcome<String>> outcomes = executor.execute(BulkStrategy.BEST_EFFORT, THREE_ITEMS,
            this::failingPerItemWork, failedOutcome(), skippedOutcome());

        assertThat(outcomes.get(0).status()).isEqualTo(BulkItemStatus.CREATED);
        assertThat(outcomes.get(FAIL_AT).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(outcomes.get(2).status()).isEqualTo(BulkItemStatus.CREATED);
        then(status).should(times(THREE_ITEMS)).createSavepoint();
        then(status).should().rollbackToSavepoint(any());
        then(transactionManager).should().commit(status);
    }

    private BulkItemOutcome<String> failingPerItemWork(final int index) {

        if (index == FAIL_AT) {

            throw new InvalidInputException("item " + index + " rejected");
        }
        return BulkItemOutcome.success(index, null, BulkItemStatus.CREATED, ROW_PREFIX + index);
    }

    private BiFunction<Integer, Throwable, BulkItemOutcome<String>> failedOutcome() {

        return (index, error) -> BulkItemOutcome.failure(index, null, BulkItemError.of(BAD_REQUEST, message(error)));
    }

    private static String message(final Throwable error) {

        final String detail = error.getMessage();

        if (detail == null) {

            return "item failed";
        }
        return "failed: " + detail;
    }

    private IntFunction<BulkItemOutcome<String>> skippedOutcome() {

        return index -> BulkItemOutcome.success(index, null, BulkItemStatus.SKIPPED, null);
    }
}
