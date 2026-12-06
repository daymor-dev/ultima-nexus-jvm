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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GrpcBatchCollector}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcBatchCollectorTest {

    /** The identity mapping, for tests that do not care about conversion. */
    private static final Function<String, String> IDENTITY = value -> value;

    /** The first streamed row. */
    private static final String FIRST_ROW = "first";

    /** The second streamed row. */
    private static final String SECOND_ROW = "second";

    /** The length of the longer sample row, asserted after mapping. */
    private static final int LONGER_ROW_LENGTH = 4;

    @Test
    void shouldInvokeOnceWithEveryRowWhenTheCallerHalfCloses() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<String>> batches = new ArrayList<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            batches.add(rows);
            return "applied " + rows.size();
        }, IDENTITY);
        requests.onNext(FIRST_ROW);
        requests.onNext(SECOND_ROW);
        requests.onCompleted();

        // One invocation for the whole batch is what makes this a bulk operation rather than a loop.
        assertThat(batches).containsExactly(List.of(FIRST_ROW, SECOND_ROW));
        assertThat(observer.received).containsExactly("applied 2");
        assertThat(observer.completed.get()).isTrue();
    }

    @Test
    void shouldPreserveArrivalOrderWhenCollecting() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<String>> batches = new ArrayList<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            batches.add(rows);
            return "ok";
        }, IDENTITY);
        requests.onNext("c");
        requests.onNext("a");
        requests.onNext("b");
        requests.onCompleted();

        // A bulk result reports one outcome per item positionally, so reordering would misattribute failures.
        assertThat(batches).containsExactly(List.of("c", "a", "b"));
    }

    @Test
    void shouldApplyNothingWhenTheCallerAbandonsTheUpload() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<String>> batches = new ArrayList<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            batches.add(rows);
            return "ok";
        }, IDENTITY);
        requests.onNext(FIRST_ROW);
        requests.onError(new IllegalStateException("connection dropped"));

        // A broken upload must be a no-op, never a partial write.
        assertThat(batches).isEmpty();
        assertThat(observer.received).isEmpty();
        assertThat(observer.completed.get()).isFalse();
    }

    @Test
    void shouldTranslateFailureIntoStatusWhenApplyingThrows() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            throw new NotFoundException("Order");
        }, IDENTITY);
        requests.onNext(FIRST_ROW);
        requests.onCompleted();

        assertThat(observer.error.get()).asInstanceOf(InstanceOfAssertFactories.throwable(StatusRuntimeException.class))
            .extracting(failure -> failure.getStatus().getCode().name())
            .isEqualTo("NOT_FOUND");
        assertThat(observer.completed.get()).isFalse();
    }

    @Test
    void shouldMapEachRowOntoItsModelWhenCollecting() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<Integer>> batches = new ArrayList<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            batches.add(rows);
            return "ok";
        }, String::length);
        requests.onNext("abcd");
        requests.onNext("ab");
        requests.onCompleted();

        assertThat(batches).containsExactly(List.of(LONGER_ROW_LENGTH, 2));
    }

    @Test
    void shouldFailTheWholeBatchWithTheRowStatusWhenOneRowCannotBeConverted() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<String>> batches = new ArrayList<>();

        final StreamObserver<String> requests = GrpcBatchCollector.collecting(observer, rows -> {

            batches.add(rows);
            return "ok";
        }, row -> {

            if (SECOND_ROW.equals(row)) {

                throw new InvalidInputException("Invalid input: tracking: must not be blank");
            }
            return row;
        });
        requests.onNext(FIRST_ROW);
        requests.onNext(SECOND_ROW);

        assertThat(observer.error.get()).asInstanceOf(InstanceOfAssertFactories.throwable(StatusRuntimeException.class))
            .extracting(failure -> failure.getStatus().getCode().name())
            .isEqualTo("INVALID_ARGUMENT");
        assertThat(batches).isEmpty();
    }

    @Test
    void shouldIgnoreWhatTheCallerStillSendsOnceTheBatchHasFailed() {

        final RecordingObserver<String> observer = new RecordingObserver<>();
        final List<List<String>> batches = new ArrayList<>();

        final StreamObserver<String> requests
            = GrpcBatchCollector.<String, String, String>collecting(observer, rows -> {

                batches.add(rows);
                return "ok";
            }, row -> {

                throw new InvalidInputException(row);
            });
        requests.onNext(FIRST_ROW);
        requests.onNext(SECOND_ROW);
        requests.onCompleted();

        // A single status ends the call: nothing is applied and nothing is written after it.
        assertThat(batches).isEmpty();
        assertThat(observer.received).isEmpty();
        assertThat(observer.completed.get()).isFalse();
    }

    /**
     * Captures what a procedure wrote, standing in for the transport.
     *
     * @param <T> the message type written.
     */
    private static final class RecordingObserver<T> implements StreamObserver<T> {

        /** Every message written, in order. */
        private final List<T> received = new ArrayList<>();

        /** Whether the call completed normally. */
        private final AtomicBoolean completed = new AtomicBoolean();

        /** The error the call ended with, empty while it has not failed. */
        private final AtomicReference<Throwable> error = new AtomicReference<>();

        @Override
        public void onNext(final T value) {

            received.add(value);
        }

        @Override
        public void onError(final Throwable failure) {

            error.set(failure);
        }

        @Override
        public void onCompleted() {

            completed.set(true);
        }
    }
}
