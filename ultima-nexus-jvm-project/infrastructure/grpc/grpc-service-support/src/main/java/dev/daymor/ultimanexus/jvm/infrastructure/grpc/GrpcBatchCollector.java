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
import java.util.function.Function;

import io.grpc.stub.StreamObserver;

/**
 * Collects a client-streamed request into the batch a bulk use case
 * accepts, then answers once with its outcome.
 *
 * <p>
 * A bulk operation takes the whole batch at once — it applies one
 * safety policy, one transaction, and one idempotency key across every
 * row, which is the property that makes it a bulk operation rather than
 * a loop. A client-streaming procedure is the transport shape that fits:
 * the caller pushes rows as it produces them without materialising the
 * entire batch in a single message, and the server replies once when the
 * caller half-closes.
 * </p>
 *
 * <p>
 * Rows are accumulated in arrival order because a bulk result reports
 * one outcome per item positionally — reordering here would misattribute
 * every failure.
 * </p>
 *
 * {@snippet :
 *
 * return GrpcBatchCollector.collecting(responseObserver, rows -> {
 *
 *     BulkResult<OrderEntity> result = service.saveAll(new BulkRequest<>(rows, null, null, null), limits);
 *     return ImportOrdersResponse.newBuilder().setSucceeded(result.successCount()).build();
 * }, request -> toModel(request.getEntity()));
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcErrorMapper
 * @since  0.9.0
 */
public final class GrpcBatchCollector {

    private GrpcBatchCollector() {

        // Not instantiable
    }

    /**
     * Returns the request observer a client-streaming procedure hands
     * back to gRPC.
     *
     * @param  <T>      the streamed request message type.
     * @param  <M>      the model type each request row maps onto.
     * @param  <R>      the single response message type.
     * @param  observer the sink the one response is written to.
     * @param  invoke   applies the collected batch and produces the
     *                  response.
     * @param  mapper   maps one streamed request onto one model.
     * @return          the observer gRPC feeds the incoming rows to.
     */
    public static <T, M, R> StreamObserver<T> collecting(
        final StreamObserver<R> observer, final Function<List<M>, R> invoke, final Function<T, M> mapper) {

        return new BatchObserver<>(observer, invoke, mapper);
    }

    /**
     * Accumulates rows until the caller half-closes, then invokes once.
     *
     * @param <T> the streamed request message type.
     * @param <M> the collected model type.
     * @param <R> the response message type.
     */
    private static final class BatchObserver<T, M, R> implements StreamObserver<T> {

        /** The sink the single response is written to. */
        private final StreamObserver<R> observer;

        /** Applies the collected batch. */
        private final Function<List<M>, R> invoke;

        /** Maps one streamed request onto one model. */
        private final Function<T, M> mapper;

        /** The rows collected so far, in arrival order. */
        private final List<M> collected = new ArrayList<>();

        /** Whether the call has already ended with a status. */
        private boolean failed;

        BatchObserver(
            final StreamObserver<R> observer, final Function<List<M>, R> invoke, final Function<T, M> mapper) {

            this.observer = observer;
            this.invoke = invoke;
            this.mapper = mapper;
        }

        @Override
        public void onNext(final T request) {

            if (!failed) {

                guarded(() -> collected.add(mapper.apply(request)));
            }
        }

        @Override
        public void onError(final Throwable failure) {

            // The caller abandoned the batch, so nothing is applied — dropping the collected rows
            // is what makes a broken upload a no-op rather than a partial write.
            collected.clear();
        }

        @Override
        public void onCompleted() {

            if (!failed) {

                guarded(() -> {

                    observer.onNext(invoke.apply(List.copyOf(collected)));
                    observer.onCompleted();
                });
            }
        }

        /**
         * Runs one step of the call, turning any failure into the call's
         * status.
         *
         * <p>
         * A row that cannot be converted — an identifier that does not
         * parse, a body that fails validation — fails the whole batch at
         * once: applying the rest would be a partial write, and the caller
         * learns the cause while still streaming instead of after it has
         * sent every row. Once failed, the call ignores what the caller
         * still sends.
         * </p>
         *
         * @param step the step to run.
         */
        @SuppressWarnings({
            "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
        })
        private void guarded(final Runnable step) {

            try {

                step.run();
            } catch (final RuntimeException failure) {

                // This is the transport boundary: every failure the conversion or the use case can raise has
                // to become a status, and anything escaping here reaches the caller as an opaque server error.
                failed = true;
                collected.clear();
                observer.onError(GrpcErrorMapper.toStatusException(failure));
            }
        }
    }
}
