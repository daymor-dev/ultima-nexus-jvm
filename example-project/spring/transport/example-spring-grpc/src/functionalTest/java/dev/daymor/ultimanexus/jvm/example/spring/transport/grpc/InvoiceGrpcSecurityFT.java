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

import java.util.Iterator;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.grpc.client.interceptor.security.BearerTokenAuthenticationInterceptor;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateInvoiceRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteInvoiceRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetInvoiceRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetOrderRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.InvoiceServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListInvoicesRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListInvoicesResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.OrderServiceGrpc;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test proving that {@code @Secured} holds over
 * gRPC exactly as it does over REST.
 *
 * <p>
 * Each case drives the real server through a generated client stub
 * carrying a different credential: none, a token that does not verify, a
 * token for a role the procedure does not admit, and a token for one it
 * does. The first two are the gRPC peer of HTTP 401, the third of HTTP
 * 403. Asserting the admitted call alongside each refusal matters: a
 * surface that refused everyone would pass every negative case on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class InvoiceGrpcSecurityFT {

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The role that reads and writes invoices. */
    private static final String CLERK = "CLERK";

    /** The role that only reads invoices. */
    private static final String AUDITOR = "AUDITOR";

    /** The invoice number the tests issue. */
    private static final String NUMBER = "INV-1";

    /** How many rows a read streams back at most. */
    private static final int PAGE_SIZE = 50;

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldReportUnauthenticatedWhenTheCallCarriesNoToken() {

        final InvoiceServiceGrpc.InvoiceServiceBlockingStub anonymous
            = InvoiceServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL));

        assertStatus(() -> anonymous.getInvoice(GetInvoiceRequest.newBuilder().setId(NUMBER).build()),
            Status.Code.UNAUTHENTICATED);
    }

    @Test
    void shouldReportUnauthenticatedWhenTheTokenDoesNotVerify() {

        final InvoiceServiceGrpc.InvoiceServiceBlockingStub forged
            = InvoiceServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
                .withInterceptors(new BearerTokenAuthenticationInterceptor("not.a.token"));

        assertStatus(() -> drain(forged), Status.Code.UNAUTHENTICATED);
    }

    @Test
    void shouldReportPermissionDeniedWhenTheReaderTriesToIssueAnInvoice() {

        assertStatus(() -> create(caller(AUDITOR)), Status.Code.PERMISSION_DENIED);
    }

    @Test
    void shouldLetTheReaderReadWhatTheWriterIssued() {

        final String id = create(caller(CLERK));

        try {

            final String number
                = caller(AUDITOR).getInvoice(GetInvoiceRequest.newBuilder().setId(id).build()).getEntity().getNumber();

            assertThat(number).isEqualTo(NUMBER);
        } finally {

            caller(CLERK).deleteInvoice(DeleteInvoiceRequest.newBuilder().setId(id).build());
        }
    }

    @Test
    void shouldReportPermissionDeniedWhenTheReaderTriesToCancelAnInvoice() {

        final String id = create(caller(CLERK));

        try {

            // Invoice names no delete role, so deletes fall back to the write roles — as they do over REST.
            assertStatus(() -> caller(AUDITOR).deleteInvoice(DeleteInvoiceRequest.newBuilder().setId(id).build()),
                Status.Code.PERMISSION_DENIED);
        } finally {

            caller(CLERK).deleteInvoice(DeleteInvoiceRequest.newBuilder().setId(id).build());
        }
    }

    @Test
    void shouldReportUnauthenticatedWhenAnUnsecuredEntityIsCalledAnonymously() {

        final OrderServiceGrpc.OrderServiceBlockingStub anonymous
            = OrderServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL));

        // The policy is application-wide: an entity declaring no roles still answers only an authenticated
        // caller, as its REST routes would.
        assertStatus(() -> anonymous.getOrder(GetOrderRequest.newBuilder().setId(NUMBER).build()),
            Status.Code.UNAUTHENTICATED);
    }

    private InvoiceServiceGrpc.InvoiceServiceBlockingStub caller(final String role) {

        return InvoiceServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
            .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(role)));
    }

    private static String create(final InvoiceServiceGrpc.InvoiceServiceBlockingStub stub) {

        final CreateInvoiceRequest.Builder create = CreateInvoiceRequest.newBuilder();
        create.getEntityBuilder().setNumber(NUMBER);
        return stub.createInvoice(create.build()).getEntity().getId();
    }

    private static int drain(final InvoiceServiceGrpc.InvoiceServiceBlockingStub stub) {

        final Iterator<ListInvoicesResponse> rows
            = stub.listInvoices(ListInvoicesRequest.newBuilder().setPageSize(PAGE_SIZE).build());
        int count = 0;

        while (rows.hasNext()) {

            rows.next();
            count++;
        }
        return count;
    }

    private static void assertStatus(final ThrowingCallable call, final Status.Code expected) {

        assertThatThrownBy(call).isInstanceOf(StatusRuntimeException.class)
            .extracting(failure -> Status.fromThrowable(failure).getCode())
            .isEqualTo(expected);
    }
}
