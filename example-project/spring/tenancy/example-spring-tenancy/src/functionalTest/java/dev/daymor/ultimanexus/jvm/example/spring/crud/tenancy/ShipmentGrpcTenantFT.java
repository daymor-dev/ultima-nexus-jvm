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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import io.grpc.ClientInterceptor;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.CreateShipmentRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.DeleteShipmentRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.GetShipmentRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.ListShipmentsRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.ListShipmentsResponse;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.ShipmentServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.grpc.UpdateShipmentRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving that a gRPC call runs as the tenant its metadata names, confined to that
 * tenant's rows on every procedure, and that a call naming no tenant is refused.
 *
 * <p>
 * Two tenants call the same generated service. Every cross-tenant case asserts both halves in one outcome list —
 * the owning tenant's call succeeding and the other tenant's call refused — because a refusal on its own also
 * passes when nobody can reach anything. Without the tenant interceptor every call below would be refused with
 * {@code INVALID_ARGUMENT}, the owning tenant's included.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class ShipmentGrpcTenantFT {

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The metadata key a call names its tenant in: the tenant header, lower-cased as gRPC metadata is. */
    private static final Metadata.Key<String> TENANT_KEY
        = Metadata.Key.of(BookingRows.TENANT_HEADER, Metadata.ASCII_STRING_MARSHALLER);

    /** The tracking number every shipment is created with. */
    private static final String TRACKING = "TRK-1";

    /** The tracking number an update writes. */
    private static final String UPDATED_TRACKING = "TRK-2";

    /** How many shipments each tenant holds in the streaming case. */
    private static final int ROWS_PER_TENANT = 3;

    /** How many rows a read streams back at most. */
    private static final int PAGE_SIZE = 100;

    /** The table the shipments are stored in. */
    private static final String TABLE = "shipment";

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** The store the shipments are read back from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearShipments() {

        new JdbcTemplate(dataSource).execute("TRUNCATE TABLE " + TABLE + " CASCADE");
    }

    @Test
    void shouldStoreTheShipmentUnderTheTenantTheCallNames() {

        final String id = create(tenant(BookingRows.ACME));

        assertThat(new JdbcTemplate(dataSource).queryForObject("SELECT tenant_id FROM " + TABLE + " WHERE id = ?",
            String.class, UUID.fromString(id))).isEqualTo(BookingRows.ACME);
    }

    @Test
    void shouldLetOnlyTheOwningTenantReadShipmentById() {

        final String acmes = create(tenant(BookingRows.ACME));

        assertThat(List.of(outcome(() -> tenant(BookingRows.ACME).getShipment(get(acmes))),
            outcome(() -> tenant(BookingRows.GLOBEX).getShipment(get(acmes)))))
            .containsExactly(Status.Code.OK, Status.Code.NOT_FOUND);
    }

    @Test
    void shouldStreamOnlyTheCallersTenantShipments() {

        final List<String> acmes = new ArrayList<>();
        final List<String> globexes = new ArrayList<>();

        for (int row = 0; row < ROWS_PER_TENANT; row++) {

            acmes.add(create(tenant(BookingRows.ACME)));
            globexes.add(create(tenant(BookingRows.GLOBEX)));
        }

        assertThat(List.of(listedIds(tenant(BookingRows.ACME)), listedIds(tenant(BookingRows.GLOBEX))))
            .containsExactly(sorted(acmes), sorted(globexes));
    }

    @Test
    void shouldLetOnlyTheOwningTenantUpdateShipment() {

        final String acmes = create(tenant(BookingRows.ACME));

        assertThat(List.of(outcome(() -> tenant(BookingRows.GLOBEX).updateShipment(update(acmes))),
            outcome(() -> tenant(BookingRows.ACME).updateShipment(update(acmes)))))
            .containsExactly(Status.Code.NOT_FOUND, Status.Code.OK);
    }

    @Test
    void shouldLetOnlyTheOwningTenantDeleteShipment() {

        final String acmes = create(tenant(BookingRows.ACME));

        // The owner's read between the two deletes proves the other tenant's refused delete left the row in
        // place, rather than removing it and answering NOT_FOUND afterwards.
        assertThat(List.of(outcome(() -> tenant(BookingRows.GLOBEX).deleteShipment(delete(acmes))),
            outcome(() -> tenant(BookingRows.ACME).getShipment(get(acmes))),
            outcome(() -> tenant(BookingRows.ACME).deleteShipment(delete(acmes)))))
            .containsExactly(Status.Code.NOT_FOUND, Status.Code.OK, Status.Code.OK);
    }

    @Test
    void shouldRefuseEveryProcedureAndStoreNothingWhenTheCallNamesNoTenant() {

        final String acmes = create(tenant(BookingRows.ACME));
        final ShipmentServiceGrpc.ShipmentServiceBlockingStub nobody = anonymousTenant();

        assertThat(List.of(outcome(() -> create(nobody)), outcome(() -> nobody.getShipment(get(acmes))),
            outcome(() -> listedIds(nobody)), outcome(() -> nobody.updateShipment(update(acmes))),
            outcome(() -> nobody.deleteShipment(delete(acmes))), storedRows()))
            .containsExactly(Status.Code.INVALID_ARGUMENT, Status.Code.INVALID_ARGUMENT, Status.Code.INVALID_ARGUMENT,
                Status.Code.INVALID_ARGUMENT, Status.Code.INVALID_ARGUMENT, 1);
    }

    private ShipmentServiceGrpc.ShipmentServiceBlockingStub tenant(final String tenant) {

        final Metadata headers = new Metadata();
        headers.put(TENANT_KEY, tenant);
        final ClientInterceptor naming = MetadataUtils.newAttachHeadersInterceptor(headers);
        return anonymousTenant().withInterceptors(naming);
    }

    private ShipmentServiceGrpc.ShipmentServiceBlockingStub anonymousTenant() {

        return ShipmentServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL));
    }

    private int storedRows() {

        return new JdbcTemplate(dataSource).queryForList("SELECT id FROM " + TABLE).size();
    }

    private static String create(final ShipmentServiceGrpc.ShipmentServiceBlockingStub stub) {

        final CreateShipmentRequest.Builder create = CreateShipmentRequest.newBuilder();
        create.getEntityBuilder().setTracking(TRACKING);
        return stub.createShipment(create.build()).getEntity().getId();
    }

    private static GetShipmentRequest get(final String id) {

        return GetShipmentRequest.newBuilder().setId(id).build();
    }

    private static UpdateShipmentRequest update(final String id) {

        final UpdateShipmentRequest.Builder update = UpdateShipmentRequest.newBuilder().setId(id);
        update.getEntityBuilder().setTracking(UPDATED_TRACKING);
        return update.build();
    }

    private static DeleteShipmentRequest delete(final String id) {

        return DeleteShipmentRequest.newBuilder().setId(id).build();
    }

    private static List<String> listedIds(final ShipmentServiceGrpc.ShipmentServiceBlockingStub stub) {

        final Iterator<ListShipmentsResponse> rows
            = stub.listShipments(ListShipmentsRequest.newBuilder().setPageSize(PAGE_SIZE).build());
        final List<String> ids = new ArrayList<>();

        while (rows.hasNext()) {

            ids.add(rows.next().getEntity().getId());
        }
        return sorted(ids);
    }

    private static List<String> sorted(final List<String> ids) {

        return ids.stream().sorted().toList();
    }

    private static Status.Code outcome(final GrpcCall call) {

        try {

            call.invoke();
            return Status.Code.OK;
        } catch (final StatusRuntimeException failure) {

            return failure.getStatus().getCode();
        }
    }

    /** One blocking procedure call, whose status is the outcome under test. */
    @FunctionalInterface
    private interface GrpcCall {

        /** Performs the call, throwing its status when the server refuses it. */
        void invoke();
    }
}
