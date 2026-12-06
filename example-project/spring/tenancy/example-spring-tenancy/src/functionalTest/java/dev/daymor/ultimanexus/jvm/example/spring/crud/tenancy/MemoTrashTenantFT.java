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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that the trash of a restorable row-level {@code @TenantScoped} entity stays inside its tenant.
 *
 * <p>
 * A soft-deleted memo is hidden from every query Hibernate builds, so the trash listing and the restore read it with
 * native SQL, which Hibernate's tenant filter does not reach. Another tenant that knows the memo's id can neither
 * restore it nor find it in its own trash; the memo's tenant can do both.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class MemoTrashTenantFT {

    /** The generated memo collection endpoint. */
    private static final String MEMOS = "/api/memos";

    /** One memo. */
    private static final String BY_ID = MEMOS + "/{id}";

    /** The restore of one deleted memo. */
    private static final String RESTORE = BY_ID + "/restore";

    /** The trash: every deleted memo of the tenant. */
    private static final String TRASH = MEMOS + "/deleted";

    /** The JSON object a created memo answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The JSON array the trash answers. */
    private static final ParameterizedTypeReference<List<Map<String, Object>>> JSON_ARRAY
        = new ParameterizedTypeReference<>() {};

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldNotRestoreAnotherTenantsDeletedMemo() {

        // Arrange
        final String id = deletedMemoOf(BookingRows.ACME);

        // Act
        client.post()
            .uri(RESTORE, id)
            .header(BookingRows.TENANT_HEADER, BookingRows.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();

        // Assert
        client.get()
            .uri(BY_ID, id)
            .header(BookingRows.TENANT_HEADER, BookingRows.ACME)
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(trashIdsOf(BookingRows.ACME)).as("still in its own tenant's trash").contains(id);
    }

    @Test
    void shouldListOnlyTheCurrentTenantsDeletedMemos() {

        // Arrange
        final String acme = deletedMemoOf(BookingRows.ACME);
        final String globex = deletedMemoOf(BookingRows.GLOBEX);

        // Act
        final List<String> trash = trashIdsOf(BookingRows.GLOBEX);

        // Assert
        assertThat(trash).contains(globex).doesNotContain(acme);
    }

    @Test
    void shouldRestoreTheTenantsOwnDeletedMemo() {

        // Arrange
        final String id = deletedMemoOf(BookingRows.ACME);

        // Act
        client.post()
            .uri(RESTORE, id)
            .header(BookingRows.TENANT_HEADER, BookingRows.ACME)
            .exchange()
            .expectStatus()
            .isNoContent();

        // Assert
        client.get()
            .uri(BY_ID, id)
            .header(BookingRows.TENANT_HEADER, BookingRows.ACME)
            .exchange()
            .expectStatus()
            .isOk();
    }

    private String deletedMemoOf(final String tenant) {

        final Map<String,
            Object> created = client.post()
                .uri(MEMOS)
                .header(BookingRows.TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", "Memo " + UUID.randomUUID()))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(created).as("a created memo answers its own representation").isNotNull();
        final String id = String.valueOf(Objects.requireNonNull(created).get("id"));
        client.delete()
            .uri(BY_ID, id)
            .header(BookingRows.TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isNoContent();
        return id;
    }

    private List<String> trashIdsOf(final String tenant) {

        final List<Map<String, Object>> trash = client.get()
            .uri(TRASH)
            .header(BookingRows.TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_ARRAY)
            .returnResult()
            .getResponseBody();
        return Objects.requireNonNull(trash).stream().map(memo -> String.valueOf(memo.get("id"))).toList();
    }
}
