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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.CrateClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for a generated typed client's create under a parent.
 *
 * <p>
 * The crate's client calls {@code POST /pallets/{palletId}/crates}, a path
 * under the pallet rather than the crate's own, and the server takes the pallet
 * from that path: the crate read back afterwards sits on the pallet it was
 * created under, though its body named none.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CrateUnderPalletClientFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "crate";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN"
    };

    /** The label the crate is created with. */
    private static final String LABEL = "CRT-1";

    /** A pallet weight the table's check allows. */
    private static final int WEIGHT_KG = 250;

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Stores the pallet the crate is created under. */
    @Autowired
    private PalletRepository pallets;

    /** Reads the crate back as the server stored it. */
    @Autowired
    private CrateRepository crates;

    @Test
    void shouldCreateTheCrateOnThePalletItsPathNames() {

        final UUID pallet = pallets.save(PalletEntity.builder().label("PLT-1").weightKg(WEIGHT_KG).build()).getId();
        final CrateClient client = new CrateClient(transport());

        final CrateEntity created = client.saveUnderPallet(pallet, CrateEntity.builder().label(LABEL).build());

        assertThat(created.getId()).as("the create answers the stored crate").isNotNull();
        assertThat(created.getLabel()).isEqualTo(LABEL);
        final CrateEntity stored = crates.findById(created.getId()).orElseThrow();
        assertThat(stored.getPallet()).as("the pallet came from the path, not the body").isNotNull();
        assertThat(stored.getPallet().getId()).isEqualTo(pallet);
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}
