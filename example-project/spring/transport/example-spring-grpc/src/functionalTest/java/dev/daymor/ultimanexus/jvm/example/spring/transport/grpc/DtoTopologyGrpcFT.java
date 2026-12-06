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

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Nested;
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

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateParcelRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateTicketRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateTicketResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteParcelRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteTicketRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetParcelRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetParcelResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetTicketRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetTicketResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ParcelServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.TicketServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.UpdateParcelRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.UpdateTicketRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test for gRPC over a DTO topology.
 *
 * <p>
 * {@link Ticket} declares separate request and response records and
 * {@link Parcel} one unified record. Each round trip below crosses the real
 * server, the generated conversions to and from those records, the generated
 * DTO mapper, and a Testcontainers database — which is what proves the
 * service binds the same records the REST surface does, rather than the
 * persistence type.
 * </p>
 *
 * <p>
 * The protobuf messages share their simple names with the source records in
 * this package, so each payload is filled through its request builder's
 * nested entity builder rather than by naming the message type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, DtoTopologyGrpcFT.StubConfig.class
})
@ActiveProfiles("test")
class DtoTopologyGrpcFT {

    /** The ticket subject the tests create. */
    private static final String SUBJECT = "Printer jammed";

    /** The ticket priority the tests create. */
    private static final int PRIORITY = 2;

    /** The subject an update writes. */
    private static final String UPDATED_SUBJECT = "Printer fixed";

    /** The ticket field a create must name. */
    private static final String SUBJECT_FIELD = "subject";

    /** The ticket field that must not be negative. */
    private static final String PRIORITY_FIELD = "priority";

    /** The parcel label the tests create. */
    private static final String LABEL = "PKG-1";

    /** The label an update writes. */
    private static final String UPDATED_LABEL = "PKG-2";

    /** The in-process channel the test transport serves. */
    private static final String IN_PROCESS = "inProcess";

    /** The role every stub calls as. */
    private static final String CALLER_ROLE = "USER";

    /** The parcel weight the tests create. */
    private static final int WEIGHT = 1200;

    /** The blocking stub for the SPLIT-topology ticket service. */
    @Autowired
    private TicketServiceGrpc.TicketServiceBlockingStub tickets;

    /** The blocking stub for the SINGLE-topology parcel service. */
    @Autowired
    private ParcelServiceGrpc.ParcelServiceBlockingStub parcels;

    private static Status.Code codeOf(final Throwable failure) {

        return Status.fromThrowable(failure).getCode();
    }

    @Nested
    class SplitTopology {

        @Test
        void shouldReadBackWhatWasCreatedThroughTheRequestAndResponseRecords() {

            final String id = createTicket();

            try {

                final GetTicketResponse read = tickets.getTicket(GetTicketRequest.newBuilder().setId(id).build());

                assertThat(read.getEntity().getId()).isEqualTo(id);
                assertThat(read.getEntity().getSubject()).isEqualTo(SUBJECT);
                assertThat(read.getEntity().getPriority()).isEqualTo(PRIORITY);
            } finally {

                deleteTicket(id);
            }
        }

        @Test
        void shouldIgnoreTheReadOnlyResolutionWhenTheCallerSendsIt() {

            final CreateTicketRequest.Builder create = ticketDraft();
            create.getEntityBuilder().setResolution("forged");
            final String id = submit(create);

            try {

                // The request record has no resolution component, so the value never reaches the use case —
                // the same outcome as a REST body carrying the member.
                assertThat(
                    tickets.getTicket(GetTicketRequest.newBuilder().setId(id).build()).getEntity().getResolution())
                    .isEmpty();
            } finally {

                deleteTicket(id);
            }
        }

        @Test
        void shouldApplyTheUpdateUnderTheProcedureIdentifier() {

            final String id = createTicket();

            try {

                final UpdateTicketRequest.Builder update = UpdateTicketRequest.newBuilder().setId(id);
                update.getEntityBuilder().setSubject(UPDATED_SUBJECT).setPriority(PRIORITY + 1);
                tickets.updateTicket(update.build());

                final GetTicketResponse read = tickets.getTicket(GetTicketRequest.newBuilder().setId(id).build());
                assertThat(read.getEntity().getId()).isEqualTo(id);
                assertThat(read.getEntity().getSubject()).isEqualTo(UPDATED_SUBJECT);
                assertThat(read.getEntity().getPriority()).isEqualTo(PRIORITY + 1);
            } finally {

                deleteTicket(id);
            }
        }

        @Test
        void shouldRefuseInvalidCreateNamingItsFieldsButAdmitValidOne() {

            final CreateTicketRequest.Builder invalid = CreateTicketRequest.newBuilder();
            invalid.getEntityBuilder().setPriority(-1);

            // The refusal is asserted next to an admitted create: a surface refusing everything would pass it alone.
            assertThatThrownBy(() -> tickets.createTicket(invalid.build())).isInstanceOf(StatusRuntimeException.class)
                .satisfies(failure -> {

                    final Status status = Status.fromThrowable(failure);
                    assertThat(status.getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(status.getDescription()).contains(SUBJECT_FIELD).contains(PRIORITY_FIELD);
                });
            final String id = createTicket();
            deleteTicket(id);
        }

        @Test
        void shouldRefuseInvalidReplacementAndKeepTheStoredRow() {

            final String id = createTicket();

            try {

                final UpdateTicketRequest.Builder update = UpdateTicketRequest.newBuilder().setId(id);
                update.getEntityBuilder().setSubject(UPDATED_SUBJECT).setPriority(-1);

                assertThatThrownBy(() -> tickets.updateTicket(update.build()))
                    .isInstanceOf(StatusRuntimeException.class)
                    .extracting(DtoTopologyGrpcFT::codeOf)
                    .isEqualTo(Status.Code.INVALID_ARGUMENT);
                assertThat(tickets.getTicket(GetTicketRequest.newBuilder().setId(id).build()).getEntity().getSubject())
                    .isEqualTo(SUBJECT);
            } finally {

                deleteTicket(id);
            }
        }

        @Test
        void shouldReportNotFoundOnceDeleted() {

            final String id = createTicket();

            deleteTicket(id);

            assertThatThrownBy(() -> tickets.getTicket(GetTicketRequest.newBuilder().setId(id).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(DtoTopologyGrpcFT::codeOf)
                .isEqualTo(Status.Code.NOT_FOUND);
        }

        private String createTicket() {

            return submit(ticketDraft());
        }

        private CreateTicketRequest.Builder ticketDraft() {

            final CreateTicketRequest.Builder create = CreateTicketRequest.newBuilder();
            create.getEntityBuilder().setSubject(SUBJECT).setPriority(PRIORITY);
            return create;
        }

        private String submit(final CreateTicketRequest.Builder create) {

            final CreateTicketResponse created = tickets.createTicket(create.build());
            return created.getEntity().getId();
        }

        private void deleteTicket(final String id) {

            tickets.deleteTicket(DeleteTicketRequest.newBuilder().setId(id).build());
        }
    }

    @Nested
    class SingleTopology {

        @Test
        void shouldReadBackWhatWasCreatedThroughTheUnifiedRecord() {

            final String id = createParcel();

            try {

                final GetParcelResponse read = parcels.getParcel(GetParcelRequest.newBuilder().setId(id).build());

                assertThat(read.getEntity().getId()).isEqualTo(id);
                assertThat(read.getEntity().getLabel()).isEqualTo(LABEL);
                assertThat(read.getEntity().getWeight()).isEqualTo(WEIGHT);
            } finally {

                deleteParcel(id);
            }
        }

        @Test
        void shouldApplyTheUpdateWhenThePayloadCarriesNoIdentifier() {

            final String id = createParcel();

            try {

                // The unified record carries the identifier; the procedure's own identifier is written into it,
                // so a payload that leaves it unset still updates the addressed parcel.
                final UpdateParcelRequest.Builder update = UpdateParcelRequest.newBuilder().setId(id);
                update.getEntityBuilder().setLabel(UPDATED_LABEL).setWeight(WEIGHT);
                parcels.updateParcel(update.build());

                assertThat(parcels.getParcel(GetParcelRequest.newBuilder().setId(id).build()).getEntity().getLabel())
                    .isEqualTo(UPDATED_LABEL);
            } finally {

                deleteParcel(id);
            }
        }

        @Test
        void shouldReportNotFoundOnceDeleted() {

            final String id = createParcel();

            deleteParcel(id);

            assertThatThrownBy(() -> parcels.getParcel(GetParcelRequest.newBuilder().setId(id).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(DtoTopologyGrpcFT::codeOf)
                .isEqualTo(Status.Code.NOT_FOUND);
        }

        private String createParcel() {

            final CreateParcelRequest.Builder create = CreateParcelRequest.newBuilder();
            create.getEntityBuilder().setLabel(LABEL).setWeight(WEIGHT);
            return parcels.createParcel(create.build()).getEntity().getId();
        }

        private void deleteParcel(final String id) {

            parcels.deleteParcel(DeleteParcelRequest.newBuilder().setId(id).build());
        }
    }

    /**
     * Supplies the blocking stubs the tests call the server through, each
     * calling as an authenticated user.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration
    static class StubConfig {

        /**
         * Returns the ticket stub bound to the running server.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the blocking stub.
         */
        @Bean
        TicketServiceGrpc.TicketServiceBlockingStub
            ticketStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return TicketServiceGrpc.newBlockingStub(channels.createChannel(IN_PROCESS))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(CALLER_ROLE)));
        }

        /**
         * Returns the parcel stub bound to the running server.
         *
         * @param  channels the channel factory the client starter provides.
         * @param  tokens   the factory minting the caller's bearer token.
         * @return          the blocking stub.
         */
        @Bean
        ParcelServiceGrpc.ParcelServiceBlockingStub
            parcelStub(final GrpcChannelFactory channels, final JwtTestFactory tokens) {

            return ParcelServiceGrpc.newBlockingStub(channels.createChannel(IN_PROCESS))
                .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole(CALLER_ROLE)));
        }
    }
}
