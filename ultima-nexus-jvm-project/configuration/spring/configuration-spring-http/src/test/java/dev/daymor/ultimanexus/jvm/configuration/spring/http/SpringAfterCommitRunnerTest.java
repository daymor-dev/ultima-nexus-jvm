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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringAfterCommitRunner} — immediate execution with no
 * active transaction, and deferral to after-commit when a synchronization is
 * active.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringAfterCommitRunnerTest {

    /** The runner under test. */
    private final SpringAfterCommitRunner runner = new SpringAfterCommitRunner();

    @AfterEach
    void clearSynchronization() {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldRunImmediatelyWhenNoTransactionActive() {

        final AtomicInteger runs = new AtomicInteger();

        runner.run(runs::incrementAndGet);

        assertThat(runs).hasValue(1);
    }

    @Test
    void shouldDeferUntilAfterCommitWhenSynchronizationActive() {

        TransactionSynchronizationManager.initSynchronization();
        final AtomicInteger runs = new AtomicInteger();

        runner.run(runs::incrementAndGet);

        assertThat(runs).as("task deferred, not run inline").hasValue(0);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(runs).as("task ran after commit").hasValue(1);
    }
}
