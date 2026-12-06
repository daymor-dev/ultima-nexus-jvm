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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc;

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

import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.CreateDispatchRequest;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.CreateDispatchResponse;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.DeleteDispatchRequest;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.DispatchServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.GetDispatchRequest;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.GetDispatchResponse;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.ListDispatchsRequest;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.ListDispatchsResponse;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.UpdateDispatchRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test for the generated gRPC surface over a
 * reactive stack.
 *
 * <p>
 * The procedures here hand the service's publisher to the framework's
 * pump rather than reading a value, so this is the test that proves the
 * bridge actually drains: a generator test can only show that the call
 * was emitted, never that a subscription completes, that rows arrive, or
 * that a failure still reaches the caller as its classified status.
 * </p>
 *
 * <p>
 * The dispatch declares separate request and response records, so every
 * round trip here also crosses the generated conversions to and from those
 * records and the generated mappers onto the reactive entity.
 * </p>
 *
 * <p>
 * Every test removes the rows it created — the context is shared across
 * the class, so a leftover row would shift a later test's counts.
 * </p>
 *
 * <p>
 * The shared stub calls as a dispatcher, who may read and write. The
 * security cases build their own stubs, because what they prove is how the
 * server answers a caller with a different credential — and each asserts
 * the refusal next to a call that is admitted, since a surface refusing
 * everyone would pass a refusal on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, DispatchReactiveGrpcFT.StubConfig.class
})
@ActiveProfiles("test")
class DispatchReactiveGrpcFT {

    /** The route a dispatch is updated to. */
    private static final String UPDATED_ROUTE = "RTE-UPDATED";

    /** The route the tests create. */
    private static final String ROUTE = "RTE-1";

    /** How many rows the streaming test creates. */
    private static final int ROW_COUNT = 3;

    /** How many rows a read streams back at most. */
    private static final int PAGE_SIZE = 50;

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The role that reads and writes dispatches. */
    private static final String DISPATCHER = "DISPATCHER";

    /** The role that only reads dispatches. */
    private static final String DRIVER = "DRIVER";

    /** The blocking stub the tests drive the server through, calling as a dispatcher. */
    @Autowired
    private DispatchServiceGrpc.DispatchServiceBlockingStub stub;

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldReturnTheCreatedDispatchWhenReadBack() {

        final String id = create(ROUTE);

        try {

            final GetDispatchResponse response = stub.getDispatch(GetDispatchRequest.newBuilder().setId(id).build());

            // A unary read over a reactive stack still answers with exactly one message: the pump
            // completes the call when the publisher does.
            assertThat(response.getEntity().getId()).isEqualTo(id);
            assertThat(response.getEntity().getRoute()).isEqualTo(ROUTE);
        } finally {

            delete(id);
        }
    }

    @Test
    void shouldStreamEveryRowWhenTheCollectionIsRead() {

        final List<String> ids = new ArrayList<>();

        for (int index = 0; index < ROW_COUNT; index++) {

            ids.add(create(ROUTE + '-' + index));
        }

        try {

            final Iterator<ListDispatchsResponse> rows
                = stub.listDispatchs(ListDispatchsRequest.newBuilder().setPageSize(PAGE_SIZE).build());
            final List<String> routes = new ArrayList<>();

            while (rows.hasNext()) {

                routes.add(rows.next().getEntity().getRoute());
            }

            // The paged publisher is flattened into one message per row — the wire contract does not
            // change with the persistence backend.
            assertThat(routes).hasSize(ROW_COUNT);
        } finally {

            ids.forEach(this::delete);
        }
    }

    @Test
    void shouldApplyTheUpdateWhenWrittenReactively() {

        final String id = create(ROUTE);

        try {

            stub.updateDispatch(UpdateDispatchRequest.newBuilder().setId(id).setEntity(payload(UPDATED_ROUTE)).build());

            final GetDispatchResponse response = stub.getDispatch(GetDispatchRequest.newBuilder().setId(id).build());

            assertThat(response.getEntity().getRoute()).isEqualTo(UPDATED_ROUTE);
        } finally {

            delete(id);
        }
    }

    @Test
    void shouldReportNotFoundWhenTheIdentifierIsUnknown() {

        final String missing = UUID.randomUUID().toString();

        // A framework failure raised inside the publisher must still reach the caller as its
        // classified status — the pump translates it, since no try/catch surrounds a reactive body.
        assertThatThrownBy(() -> stub.getDispatch(GetDispatchRequest.newBuilder().setId(missing).build()))
            .isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> ((StatusRuntimeException) failure).getStatus().getCode())
            .isEqualTo(Status.Code.NOT_FOUND);
    }

    @Test
    void shouldRejectTheMalformedIdentifierWhenReading() {

        assertThatThrownBy(() -> stub.getDispatch(GetDispatchRequest.newBuilder().setId("not-a-uuid").build()))
            .isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> ((StatusRuntimeException) failure).getStatus().getCode())
            .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void shouldReportUnauthenticatedWhenTheCallCarriesNoToken() {

        final DispatchServiceGrpc.DispatchServiceBlockingStub anonymous
            = DispatchServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL));

        assertThatThrownBy(() -> anonymous.getDispatch(GetDispatchRequest.newBuilder().setId(ROUTE).build()))
            .isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> ((StatusRuntimeException) failure).getStatus().getCode())
            .isEqualTo(Status.Code.UNAUTHENTICATED);
    }

    @Test
    void shouldLetTheDriverReadButNotWriteWhenTheRoleAdmitsReadsOnly() {

        final DispatchServiceGrpc.DispatchServiceBlockingStub driver
            = DispatchServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(DRIVER)));
        final String id = create(ROUTE);

        try {

            assertThat(driver.getDispatch(GetDispatchRequest.newBuilder().setId(id).build()).getEntity().getRoute())
                .isEqualTo(ROUTE);
            assertThatThrownBy(
                () -> driver.createDispatch(CreateDispatchRequest.newBuilder().setEntity(payload(ROUTE)).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(failure -> ((StatusRuntimeException) failure).getStatus().getCode())
                .isEqualTo(Status.Code.PERMISSION_DENIED);
        } finally {

            delete(id);
        }
    }

    @Test
    void shouldAllocateTheIdentifierWhenThePayloadNamesOne() {

        final String forged = UUID.randomUUID().toString();

        // The request record leaves the identifier off, so a payload naming one cannot choose the row's key.
        final String id = stub
            .createDispatch(
                CreateDispatchRequest.newBuilder().setEntity(payload(ROUTE).toBuilder().setId(forged)).build())
            .getEntity()
            .getId();

        try {

            assertThat(id).isNotEmpty().isNotEqualTo(forged);
            assertThat(stub.getDispatch(GetDispatchRequest.newBuilder().setId(id).build()).getEntity().getRoute())
                .isEqualTo(ROUTE);
        } finally {

            delete(id);
        }
    }

    private String create(final String route) {

        final CreateDispatchResponse response
            = stub.createDispatch(CreateDispatchRequest.newBuilder().setEntity(payload(route)).build());
        return response.getEntity().getId();
    }

    private void delete(final String id) {

        stub.deleteDispatch(DeleteDispatchRequest.newBuilder().setId(id).build());
    }

    /**
     * Builds the protobuf payload.
     *
     * <p>
     * The generated message is named after this package's own
     * {@code Dispatch} record and so cannot be imported here; this is the
     * single place that names it by its fully-qualified name.
     * </p>
     *
     * @param  route the route the dispatch travels.
     * @return       the payload message.
     */
    private static dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.Dispatch payload(final String route) {

        return dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc.grpc.Dispatch.newBuilder()
            .setRoute(route)
            .build();
    }

    /** Binds the stub to the running server, calling as a dispatcher. */
    @TestConfiguration
    static class StubConfig {

        /**
         * Returns the blocking stub bound to the running server.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the blocking stub.
         */
        @Bean
        DispatchServiceGrpc.DispatchServiceBlockingStub
            dispatchStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return DispatchServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(DISPATCHER)));
        }
    }
}
