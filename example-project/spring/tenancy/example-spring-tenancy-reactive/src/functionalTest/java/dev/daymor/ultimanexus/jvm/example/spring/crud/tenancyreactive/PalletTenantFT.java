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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the references and the attachments of a {@code @TenantScoped} reactive entity stay inside the caller's tenant.
 *
 * <p>
 * A pallet stores its depot by identifier, so a write naming another tenant's depot is refused as a missing one and
 * nothing is stored. Its delivery note is a file whose routes read the pallet through the confined adapter first:
 * another tenant's pallet answers {@code 404} on the listing, a download, a byte range, an upload and a removal, and
 * the many-owner lookup lists nothing for it, while the owning tenant keeps every route.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ReactiveStack.WEB_APPLICATION_TYPE)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.tenancy.resolver=HEADER"
})
class PalletTenantFT {

    /** The generated pallet collection. */
    private static final String PALLETS = "/api/pallets";

    /** The generated depot collection. */
    private static final String DEPOTS = "/api/depots";

    /** The delivery note's segment below a pallet. */
    private static final String NOTE = "/note";

    /** The pallet table. */
    private static final String PALLET_TABLE = "pallet";

    /** The status a row of another tenant answers, exactly as a missing one does. */
    private static final int NOT_FOUND = 404;

    /** The status of a successful read. */
    private static final int OK = 200;

    /** The status of a successful byte range. */
    private static final int PARTIAL_CONTENT = 206;

    /** The multipart part every upload sends. */
    private static final String PART = "file";

    /** The delivery note's bytes. */
    private static final byte[] CONTENT = "delivery-note-payload".getBytes(StandardCharsets.UTF_8);

    /** The delivery note's name. */
    private static final String FILENAME = "note.txt";

    /** The first bytes of a file, asked for as a range. */
    private static final String FIRST_BYTES = "bytes=0-3";

    /** The barcode both tenants give their first pallet. */
    private static final String BARCODE = "B-1";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The plain SQL access to the database the application writes. */
    @Autowired
    private DatabaseClient database;

    /** The reactive client reaching the running application. */
    private WebTestClient client;

    /** The tenant-aware request helper. */
    private TenantRequests requests;

    @BeforeEach
    void setUp() {

        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        requests = new TenantRequests(client, database);
        requests.clean();
    }

    @Test
    void shouldRefuseThePalletNamingAnotherTenantsDepotAsTheMissingOne() {

        final String acmeDepot = requests.create(TenantRequests.ACME, DEPOTS, "{\"code\":\"HQ\",\"capacity\":5}");
        final String foreign = pallet(BARCODE, acmeDepot);

        assertThat(
            requests.status(TenantRequests.GLOBEX, HttpMethod.POST, PALLETS, MediaType.APPLICATION_JSON, foreign))
            .as("the depot is another tenant's, so it reads as missing")
            .isEqualTo(NOT_FOUND);
        assertThat(requests.read(TenantRequests.GLOBEX, PALLETS)).as("nothing was stored").doesNotContain(BARCODE);

        final String own = requests.create(TenantRequests.ACME, PALLETS, foreign);

        assertThat(requests.storedTenant(PALLET_TABLE, own)).isEqualTo(TenantRequests.ACME);
        assertThat(requests.read(TenantRequests.ACME, PALLETS + '/' + own)).contains(acmeDepot);
    }

    @Test
    void shouldStoreTheSameBarcodeOnceForEachTenant() {

        final String acme = requests.create(TenantRequests.ACME, PALLETS, firstPallet());
        final String globex = requests.create(TenantRequests.GLOBEX, PALLETS, firstPallet());

        assertThat(acme).isNotEqualTo(globex);
        assertThat(requests.read(TenantRequests.ACME, PALLETS)).contains(acme).doesNotContain(globex);
        assertThat(requests.read(TenantRequests.GLOBEX, PALLETS)).contains(globex).doesNotContain(acme);
    }

    @Test
    void shouldAnswerEveryFileRouteOfAnotherTenantsPalletAsForTheMissingOne() {

        final String pallet = requests.create(TenantRequests.ACME, PALLETS, firstPallet());
        final String note = upload(TenantRequests.ACME, pallet);
        final String missing = "00000000-0000-0000-0000-000000000000";
        final String route = PALLETS + '/' + pallet + NOTE;

        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, route)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, route + '/' + note)).isEqualTo(NOT_FOUND);
        assertThat(ranged(TenantRequests.GLOBEX, route + '/' + note)).isEqualTo(NOT_FOUND);
        assertThat(uploadStatus(TenantRequests.GLOBEX, pallet)).as("an upload to another tenant's pallet")
            .isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.DELETE, route + '/' + note)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, PALLETS + '/' + missing + NOTE))
            .as("exactly what a missing pallet answers")
            .isEqualTo(NOT_FOUND);
        assertThat(lookup(TenantRequests.GLOBEX, pallet)).as("the lookup lists nothing for a pallet out of reach")
            .isEqualTo("[]");

        assertThat(requests.status(TenantRequests.ACME, HttpMethod.GET, route)).isEqualTo(OK);
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.GET, route + '/' + note)).isEqualTo(OK);
        assertThat(ranged(TenantRequests.ACME, route + '/' + note)).isEqualTo(PARTIAL_CONTENT);
        assertThat(lookup(TenantRequests.ACME, pallet)).contains(note);
        assertThat(requests.read(TenantRequests.ACME, route)).as("the refused upload stored nothing").contains(note);
    }

    private String upload(final String tenant, final String pallet) {

        final UUID stored = Objects.requireNonNull(multipart(tenant, pallet).expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody(), "an upload answers the identifier of the stored file");

        return stored.toString();
    }

    private int uploadStatus(final String tenant, final String pallet) {

        return multipart(tenant, pallet).returnResult(String.class).getStatus().value();
    }

    private WebTestClient.ResponseSpec multipart(final String tenant, final String pallet) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedBytes(CONTENT, FILENAME)).filename(FILENAME).contentType(MediaType.TEXT_PLAIN);

        return client.post()
            .uri(PALLETS + '/' + pallet + NOTE)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange();
    }

    private int ranged(final String tenant, final String route) {

        return client.get()
            .uri(route)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .header("Range", FIRST_BYTES)
            .exchange()
            .returnResult(String.class)
            .getStatus()
            .value();
    }

    private String lookup(final String tenant, final String pallet) {

        return requests.read(tenant, PALLETS + NOTE + "/by-owners?ownerIds=" + pallet);
    }

    private static String firstPallet() {

        return "{\"barcode\":\"" + BARCODE + "\"}";
    }

    private static String pallet(final String barcode, final String depot) {

        return "{\"barcode\":\"%s\",\"depot\":{\"id\":\"%s\",\"code\":\"HQ\",\"capacity\":5}}".formatted(barcode,
            depot);
    }

    /**
     * Bytes reporting the file name the multipart part carries.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedBytes extends ByteArrayResource {

        /** The file name. */
        private final String name;

        /**
         * Creates the resource.
         *
         * @param content the bytes.
         * @param name    the file name.
         */
        NamedBytes(final byte[] content, final String name) {

            super(content);
            this.name = name;
        }

        @Override
        public String getFilename() {

            return name;
        }
    }
}
