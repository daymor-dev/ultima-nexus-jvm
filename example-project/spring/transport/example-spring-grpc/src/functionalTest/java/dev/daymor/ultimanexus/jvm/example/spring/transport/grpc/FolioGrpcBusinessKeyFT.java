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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.grpc.client.interceptor.security.BearerTokenAuthenticationInterceptor;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateFolioRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.Folio;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.FolioServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetFolioByBusinessKeyRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the lookup by a compound business key over gRPC.
 *
 * <p>
 * The pair names one row: the folio of another region with the same serial, or of the same region with another serial,
 * is a different key and answers {@code NOT_FOUND}.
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
class FolioGrpcBusinessKeyFT {

    /** The region the folio is filed in. */
    private static final String REGION = "EU-WEST";

    /** A region another folio is filed in. */
    private static final String OTHER_REGION = "EU-EAST";

    /** A region no folio is filed in. */
    private static final String UNKNOWN_REGION = "EU-NORTH";

    /** The folio's serial number within its region. */
    private static final int SERIAL = 7;

    /** The title the folio is created with. */
    private static final String TITLE = "Manifest";

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** Mints the caller's bearer token. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldAnswerTheFolioHoldingBothPropertiesWhenTheKeyIsCompound() {

        final String id = create(REGION, SERIAL);

        final Folio found = stub().getFolioByBusinessKey(lookup(REGION, SERIAL)).getEntity();

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getTitle()).isEqualTo(TITLE);
    }

    @Test
    void shouldAnswerNotFoundWhenOnlyOneHalfOfTheKeyMatches() {

        create(OTHER_REGION, SERIAL);

        // The other half differs: neither the region alone nor the serial alone names the folio.
        assertThat(code(lookup(OTHER_REGION, SERIAL + 1))).isEqualTo(Status.Code.NOT_FOUND);
        assertThat(code(lookup(UNKNOWN_REGION, SERIAL))).isEqualTo(Status.Code.NOT_FOUND);
        assertThat(code(lookup(OTHER_REGION, SERIAL))).isEqualTo(Status.Code.OK);
    }

    @Test
    void shouldAnswerInvalidArgumentNamingTheFieldWhenTheRegionIsUnset() {

        final StatusRuntimeException failure = failure(lookup("", SERIAL));

        assertThat(failure.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(failure.getStatus().getDescription()).contains("region");
    }

    private Status.Code code(final GetFolioByBusinessKeyRequest request) {

        try {

            stub().getFolioByBusinessKey(request);
            return Status.Code.OK;
        } catch (final StatusRuntimeException failure) {

            return failure.getStatus().getCode();
        }
    }

    private StatusRuntimeException failure(final GetFolioByBusinessKeyRequest request) {

        try {

            stub().getFolioByBusinessKey(request);
            throw new AssertionError("The lookup was expected to fail");
        } catch (final StatusRuntimeException failure) {

            return failure;
        }
    }

    private FolioServiceGrpc.FolioServiceBlockingStub stub() {

        return FolioServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
            .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForRole("USER")));
    }

    private String create(final String region, final int serial) {

        final CreateFolioRequest.Builder create = CreateFolioRequest.newBuilder();
        create.getEntityBuilder().setRegion(region).setSerial(serial).setTitle(TITLE);
        return stub().createFolio(create.build()).getEntity().getId();
    }

    private static GetFolioByBusinessKeyRequest lookup(final String region, final int serial) {

        return GetFolioByBusinessKeyRequest.newBuilder().setRegion(region).setSerial(serial).build();
    }
}
