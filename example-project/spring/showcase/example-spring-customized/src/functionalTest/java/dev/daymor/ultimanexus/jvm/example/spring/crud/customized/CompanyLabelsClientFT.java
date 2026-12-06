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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.CompanyClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Functional test for a generated typed client's linked-collection read, paged
 * page by page against the running server.
 *
 * <p>
 * The server answers such a read with one page, whatever the client asks, so a
 * client that could not name the page saw the server's default page and
 * nothing past it. Three linked labels read two at a time prove the client
 * reaches every one of them. Pages are numbered from one, and a page before
 * the first is refused rather than answered with the first page again.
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
class CompanyLabelsClientFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "company";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN"
    };

    /** How many labels the company is linked to. */
    private static final int LINKED = 3;

    /** The page size the reads ask for, smaller than {@link #LINKED}. */
    private static final int PAGE_SIZE = 2;

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Stores the labels the company is linked to. */
    @Autowired
    private LabelRepository labels;

    @Test
    void shouldReadEveryLinkedLabelPageByPage() {

        final CompanyClient client = new CompanyClient(transport());
        final UUID company
            = client.save(CompanyEntity.builder().name("Paged Labels Ltd").status(CompanyStatus.ACTIVE).build())
                .getId();
        final List<UUID> linked = new ArrayList<>();

        for (int index = 0; index < LINKED; index++) {

            final UUID label = labels.save(LabelEntity.builder().label("label-" + index).build()).getId();
            client.linkLabels(company, label);
            linked.add(label);
        }

        final ClientPage<LabelEntity> first = client.findLabels(company, 1, PAGE_SIZE);
        final ClientPage<LabelEntity> second = client.findLabels(company, 2, PAGE_SIZE);

        assertThat(first.content()).as("the first page holds the page size").hasSize(PAGE_SIZE);
        assertThat(second.content()).as("the second page holds the rest").hasSize(LINKED - PAGE_SIZE);
        final List<UUID> read = new ArrayList<>();
        first.content().forEach(label -> read.add(label.getId()));
        second.content().forEach(label -> read.add(label.getId()));
        assertThat(read).as("the two pages together hold every linked label, once")
            .containsExactlyInAnyOrderElementsOf(linked);
    }

    @Test
    void shouldRefusePageBeforeTheFirstAsBadRequest() {

        final CompanyClient client = new CompanyClient(transport());
        final UUID company
            = client.save(CompanyEntity.builder().name("Zero Page Ltd").status(CompanyStatus.ACTIVE).build()).getId();

        assertThatThrownBy(() -> client.findLabels(company, 0, PAGE_SIZE)).isInstanceOf(ClientException.class)
            .hasMessageContaining("status 400");
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}
