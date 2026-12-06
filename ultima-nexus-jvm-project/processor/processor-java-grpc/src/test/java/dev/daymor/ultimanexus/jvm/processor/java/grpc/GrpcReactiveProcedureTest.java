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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive procedure bodies
 * {@link GrpcServiceClassGenerator} emits.
 *
 * <p>
 * A reactive entity publishes the same {@code .proto} as a blocking one —
 * only the procedure body differs, because the service answers with a
 * publisher the pump has to drain rather than a value the procedure can
 * write inline.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcReactiveProcedureTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** The unary read's signature, identical on both stacks. */
    private static final String READ_SIGNATURE = "public void getOrder(final GetOrderRequest request,";

    /** The collection read's signature, identical on both stacks. */
    private static final String LIST_SIGNATURE = "public void listOrders(final ListOrdersRequest request,";

    /** The stub base the service extends, identical on both stacks. */
    private static final String STUB_BASE = "class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase";

    @Test
    void shouldPumpTheUnaryReadWhenTheStackIsReactive() {

        final String source = generate();

        assertThat(source).contains("GrpcPublisherPump.single(service.findById(id), responseObserver");
    }

    @Test
    void shouldFlattenThePagedReadWhenTheStackIsReactive() {

        final String source = generate();

        // A reactive paged read publishes pages, but the wire contract is one message per row.
        assertThat(source).contains("GrpcPublisherPump.streamPages(service.findAllPage(");
    }

    @Test
    void shouldNotBlockOnTheServiceWhenTheStackIsReactive() {

        final String source = generate();

        // Assigning the call to a local is exactly the blocking shape a reactive service cannot satisfy.
        assertThat(source).doesNotContain("final OrderEntity result = service.findById(id)")
            .doesNotContain("for (final OrderEntity result: service.findAll(");
    }

    @Test
    void shouldGuardTheSynchronousSetupWhenTheStackIsReactive() {

        final String source = generate();

        // The pump maps a failure the PUBLISHER raises, but decoding the identifier and assembling
        // the model still throw on the calling thread — unguarded, those reach the caller as UNKNOWN
        // rather than their classified status.
        assertThat(source).contains("catch (RuntimeException failure)")
            .contains("responseObserver.onError(GrpcErrorMapper.toStatusException(failure))");
    }

    @Test
    void shouldAcknowledgeFromTheEmptyPublisherWhenDeletingReactively() {

        final String source = generate();

        // A reactive delete publishes nothing, so the acknowledgement is built without an element.
        assertThat(source).contains("GrpcPublisherPump.acknowledge(service.deleteById(id), responseObserver, () ->");
    }

    @Test
    void shouldEmitTheSameContractWhicheverStackBacksIt() {

        final String reactive = generate();
        final String blocking
            = new GrpcServiceClassGenerator(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of()), PROCESSOR)
                .generate()
                .toString();

        // The procedure signatures are the transport contract; only the bodies may differ.
        assertThat(reactive).contains(READ_SIGNATURE).contains(LIST_SIGNATURE).contains(STUB_BASE);
        assertThat(blocking).contains(READ_SIGNATURE).contains(LIST_SIGNATURE).contains(STUB_BASE);
    }

    private static String generate() {

        return new GrpcServiceClassGenerator(GrpcFixtures.metadata(GrpcFixtures.reactivePlan(), List.of()), PROCESSOR)
            .generate()
            .toString();
    }
}
