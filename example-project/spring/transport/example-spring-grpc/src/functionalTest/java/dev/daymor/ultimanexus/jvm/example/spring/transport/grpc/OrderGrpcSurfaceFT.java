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
import java.util.UUID;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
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

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateOrderRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateOrderResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteOrderRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetOrderRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetOrderResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListOrdersRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListOrdersResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.Order;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.OrderServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.UpdateOrderRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test for the generated gRPC surface.
 *
 * <p>
 * Drives the real gRPC server with a real generated client stub against a
 * Testcontainers database, which is what proves the generated
 * {@code .proto}, the generated service, and the framework's support
 * beans actually fit together — something no amount of generator
 * string-matching can show.
 * </p>
 *
 * <p>
 * Every test removes the rows it created: the context is shared across
 * the class, so a leftover row would shift a later test's counts.
 * </p>
 *
 * <p>
 * The stub presents a bearer token on every call: the application secures
 * its gRPC surface as a whole, so even an entity that declares no roles
 * answers only an authenticated caller.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, OrderGrpcSurfaceFT.StubConfig.class
})
@ActiveProfiles("test")
class OrderGrpcSurfaceFT {

    /** The order reference the tests create. */
    private static final String REFERENCE = "ORD-1";

    /** How many rows the streaming test creates. */
    private static final int ROW_COUNT = 3;

    /** The blocking stub the tests drive the server through. */
    @Autowired
    private OrderServiceGrpc.OrderServiceBlockingStub stub;

    @Test
    void shouldReturnTheCreatedOrderWhenReadBack() {

        final String id = create(REFERENCE);

        try {

            final GetOrderResponse response = stub.getOrder(GetOrderRequest.newBuilder().setId(id).build());

            assertThat(response.getEntity().getId()).isEqualTo(id);
            assertThat(response.getEntity().getReference()).isEqualTo(REFERENCE);
        } finally {

            delete(id);
        }
    }

    @Test
    void shouldEmitOneMessagePerRowWhenTheCollectionIsStreamed() {

        final List<String> created = new ArrayList<>();

        for (int index = 0; index < ROW_COUNT; index++) {

            created.add(create(REFERENCE + '-' + index));
        }

        try {

            final Iterator<ListOrdersResponse> rows
                = stub.listOrders(ListOrdersRequest.newBuilder().setPageSize(ROW_COUNT).build());
            int emitted = 0;

            while (rows.hasNext()) {

                rows.next();
                emitted++;
            }

            // A server-streaming procedure emits one message per row rather than one collection message.
            assertThat(emitted).isEqualTo(ROW_COUNT);
        } finally {

            created.forEach(OrderGrpcSurfaceFT.this::delete);
        }
    }

    @Test
    void shouldApplyTheNewStateWhenUpdated() {

        final String id = create(REFERENCE);

        try {

            stub.updateOrder(UpdateOrderRequest.newBuilder().setId(id).setEntity(payload("ORD-2")).build());

            assertThat(stub.getOrder(GetOrderRequest.newBuilder().setId(id).build()).getEntity().getReference())
                .isEqualTo("ORD-2");
        } finally {

            delete(id);
        }
    }

    @Test
    void shouldReportNotFoundWhenTheOrderDoesNotExist() {

        final String missing = UUID.randomUUID().toString();

        // The framework's NotFoundException has to reach the caller as the standard status a generated
        // client in any language understands, not as an opaque server error.
        assertThatThrownBy(() -> stub.getOrder(GetOrderRequest.newBuilder().setId(missing).build()))
            .isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> Status.fromThrowable(failure).getCode())
            .isEqualTo(Status.Code.NOT_FOUND);
    }

    @Test
    void shouldReportInvalidArgumentWhenTheIdentifierIsMalformed() {

        assertThatThrownBy(() -> stub.getOrder(GetOrderRequest.newBuilder().setId("not-a-uuid").build()))
            .isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> Status.fromThrowable(failure).getCode())
            .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    private String create(final String reference) {

        final CreateOrderResponse response
            = stub.createOrder(CreateOrderRequest.newBuilder().setEntity(payload(reference)).build());
        return response.getEntity().getId();
    }

    /**
     * Builds the protobuf payload carrying an order's state.
     *
     * @param  reference the order reference to set.
     * @return           the payload message.
     */
    private static Order payload(final String reference) {

        return Order.newBuilder().setReference(reference).build();
    }

    private void delete(final String id) {

        stub.deleteOrder(DeleteOrderRequest.newBuilder().setId(id).build());
    }

    /**
     * Supplies the blocking stub the tests call the server through.
     *
     * <p>
     * The stub is built from the channel factory rather than declared as
     * a scanned client, so the test reaches the server the application
     * actually started on its ephemeral port.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration
    static class StubConfig {

        /**
         * Returns the blocking stub bound to the running server, calling as
         * an authenticated user.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the blocking stub.
         */
        @Bean
        OrderServiceGrpc.OrderServiceBlockingStub
            orderStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return OrderServiceGrpc.newBlockingStub(channels.createChannel("inProcess"))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole("USER")));
        }
    }
}
