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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.grpc.client.interceptor.security.BearerTokenAuthenticationInterceptor;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteShipmentRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ImportShipmentsRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ImportShipmentsResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListShipmentsRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListShipmentsResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.Shipment;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ShipmentServiceGrpc;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the generated client-streaming batch
 * procedure.
 *
 * <p>
 * Pairing {@code @Bulk} with {@code @ExposeGrpc} publishes
 * {@code ImportShipments} as a client-streaming {@code rpc}. Only driving
 * it against the real server proves what the generator cannot: that the
 * collector gathers the streamed rows, hands them to the bulk use case in
 * a single call, and answers once with counts the caller can act on.
 * </p>
 *
 * <p>
 * Every test removes the rows it created — the context is shared across
 * the class, so a leftover row would shift a later test's counts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, ShipmentBatchGrpcFT.StubConfig.class
})
@ActiveProfiles("test")
class ShipmentBatchGrpcFT {

    /** How many rows the batch uploads. */
    private static final int BATCH_SIZE = 3;

    /** How long a streamed call may take before the test gives up. */
    private static final int TIMEOUT_SECONDS = 30;

    /** How many rows a read streams back at most. */
    private static final int PAGE_SIZE = 50;

    /** The async stub, required because a blocking stub cannot send a request stream. */
    @Autowired
    private ShipmentServiceGrpc.ShipmentServiceStub stub;

    /** The blocking stub, used to read the batch back and clean up. */
    @Autowired
    private ShipmentServiceGrpc.ShipmentServiceBlockingStub blockingStub;

    @Test
    void shouldReportEveryRowAsWrittenWhenTheBatchIsUploaded() throws InterruptedException {

        final ImportShipmentsResponse outcome = upload("SHP-A", "SHP-B", "SHP-C");

        try {

            // One answer for the whole batch is the point of a client-streaming write: the caller
            // pushed three messages and gets a single outcome back.
            assertThat(outcome.getSucceeded()).isEqualTo(BATCH_SIZE);
            assertThat(outcome.getFailed()).isZero();
        } finally {

            deleteAll();
        }
    }

    @Test
    void shouldPersistEveryStreamedRowWhenTheBatchCompletes() throws InterruptedException {

        upload("SHP-D", "SHP-E");

        try {

            final List<String> tracking = readAllTracking();

            // The rows have to be readable afterwards — a batch that reports success without
            // writing would pass the count assertion above and still be broken.
            assertThat(tracking).containsExactlyInAnyOrder("SHP-D", "SHP-E");
        } finally {

            deleteAll();
        }
    }

    @Test
    void shouldWriteNothingWhenTheCallerAbandonsTheUpload() throws InterruptedException {

        final CountDownLatch done = new CountDownLatch(1);
        final StreamObserver<ImportShipmentsRequest> requests
            = stub.importShipments(new CollectingObserver(new AtomicReference<>(), done));

        requests.onNext(request("SHP-ABANDONED"));
        requests.onError(new IllegalStateException("caller gave up"));
        // The call terminates without an outcome message, so the latch is released by onError rather
        // than by a response. Waiting simply lets the server finish before the rows are read back.
        assertThat(done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

        // An abandoned upload must be a no-op rather than a partial write.
        assertThat(readAllTracking()).isEmpty();
    }

    private ImportShipmentsResponse upload(final String... tracking) throws InterruptedException {

        final AtomicReference<ImportShipmentsResponse> outcome = new AtomicReference<>();
        final CountDownLatch done = new CountDownLatch(1);
        final StreamObserver<ImportShipmentsRequest> requests
            = stub.importShipments(new CollectingObserver(outcome, done));

        for (final String value: tracking) {

            requests.onNext(request(value));
        }
        requests.onCompleted();
        assertThat(done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        return outcome.get();
    }

    private static ImportShipmentsRequest request(final String tracking) {

        return ImportShipmentsRequest.newBuilder()
            .setEntity(Shipment.newBuilder().setTracking(tracking).build())
            .build();
    }

    private List<String> readAllTracking() {

        final Iterator<ListShipmentsResponse> rows
            = blockingStub.listShipments(ListShipmentsRequest.newBuilder().setPageSize(PAGE_SIZE).build());
        final List<String> tracking = new ArrayList<>();

        while (rows.hasNext()) {

            tracking.add(rows.next().getEntity().getTracking());
        }
        return tracking;
    }

    private void deleteAll() {

        final Iterator<ListShipmentsResponse> rows
            = blockingStub.listShipments(ListShipmentsRequest.newBuilder().setPageSize(PAGE_SIZE).build());
        final List<String> ids = new ArrayList<>();

        while (rows.hasNext()) {

            ids.add(rows.next().getEntity().getId());
        }

        for (final String id: ids) {

            blockingStub.deleteShipment(DeleteShipmentRequest.newBuilder().setId(id).build());
        }
    }

    /** Captures the single response a client-streaming call answers with. */
    private record CollectingObserver(AtomicReference<ImportShipmentsResponse> outcome, CountDownLatch done)
        implements StreamObserver<ImportShipmentsResponse> {

        @Override
        public void onNext(final ImportShipmentsResponse response) {

            outcome.set(response);
        }

        @Override
        public void onError(final Throwable failure) {

            done.countDown();
        }

        @Override
        public void onCompleted() {

            done.countDown();
        }
    }

    /** Binds both stubs to the running server, calling as an authenticated user. */
    @TestConfiguration
    static class StubConfig {

        /** The role the caller's token carries; the entity names none, so any authenticated caller works. */
        private static final String ROLE = "USER";

        /**
         * Returns the async stub, the only kind able to send a request
         * stream.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the async stub.
         */
        @Bean
        ShipmentServiceGrpc.ShipmentServiceStub
            shipmentStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return ShipmentServiceGrpc.newStub(channels.createChannel("inProcess"))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(ROLE)));
        }

        /**
         * Returns the blocking stub used for the unary reads and cleanup.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the blocking stub.
         */
        @Bean
        ShipmentServiceGrpc.ShipmentServiceBlockingStub
            shipmentBlockingStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return ShipmentServiceGrpc.newBlockingStub(channels.createChannel("inProcess"))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(ROLE)));
        }
    }
}
