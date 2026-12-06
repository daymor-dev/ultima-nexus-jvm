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

import org.springframework.dao.DataAccessException;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Transaction-free {@link BulkTransactionExecutor} for the mixin
 * tests: runs the per-item closures sequentially and isolates a
 * throwing item to its own {@code FAILED} outcome (the
 * {@link BulkStrategy#PARTIAL} contract). The strategy argument is
 * ignored — the mixin tests exercise the outcome-building logic,
 * not the transaction demarcation, which is covered separately by
 * {@code SpringBulkTransactionExecutorTest}.
 */
final class FakeBulkTransactionExecutor implements BulkTransactionExecutor {

    @Override
    public <R> List<BulkItemOutcome<R>> execute(
        final BulkStrategy strategy, final int itemCount, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome,
        final IntFunction<BulkItemOutcome<R>> skippedOutcome) {

        final List<BulkItemOutcome<R>> outcomes = new ArrayList<>(itemCount);

        for (int index = 0; index < itemCount; index++) {

            try {

                outcomes.add(perItemWork.apply(index));
            } catch (final BaseException | DataAccessException ex) {

                outcomes.add(failedOutcome.apply(index, ex));
            }
        }
        return outcomes;
    }

    @Override
    public void verify(final Runnable check) {

        check.run();
    }
}
