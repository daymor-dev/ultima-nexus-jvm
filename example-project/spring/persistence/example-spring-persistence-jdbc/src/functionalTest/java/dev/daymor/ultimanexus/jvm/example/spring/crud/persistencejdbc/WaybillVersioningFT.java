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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the optimistic locking of a versioned Spring Data JDBC entity, against a real
 * PostgreSQL through the generated MVC controller, service and JDBC adapter.
 *
 * <p>
 * The cases decide what {@code versioned = true} promises on this store: every read, create and write answers the
 * {@code ETag} of the row it describes; a write advances it; an {@code If-Match} naming a version that is no longer
 * current is {@code 412} and leaves the row untouched; and one naming the current version succeeds. The generated
 * suites assert the same contract against a back-door seed; these cases drive it through the write endpoints.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class WaybillVersioningFT {

    /** The base path the {@code Waybill} entity is exposed at. */
    private static final String PATH = "/api/waybills";

    /** The path template of a waybill addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The number property of the request and response bodies. */
    private static final String NUMBER = "number";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The number a rewrite gives the waybill. */
    private static final String REWRITTEN = "rewritten";

    /** The merge-patch media type. */
    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldAnswerTheEtagOfTheRowWhenCreatedAndRead() {

        final EntityExchangeResult<Map<String, Object>> created = create(unique());
        final String etag = created.getResponseHeaders().getETag();

        assertThat(etag).as("a created waybill answers its ETag").isNotBlank();
        assertThat(read(idOf(created)).getResponseHeaders().getETag()).as("a read answers the same ETag")
            .isEqualTo(etag);
    }

    @Test
    void shouldAdvanceTheEtagWhenRewritten() {

        final EntityExchangeResult<Map<String, Object>> created = create(unique());
        final String id = idOf(created);

        final EntityExchangeResult<Map<String, Object>> rewritten = put(id, REWRITTEN, null);

        assertThat(rewritten.getResponseHeaders().getETag()).as("the rewrite answers a new ETag")
            .isNotBlank()
            .isNotEqualTo(created.getResponseHeaders().getETag());
        assertThat(read(id).getResponseHeaders().getETag()).as("a later read answers the rewrite's ETag")
            .isEqualTo(rewritten.getResponseHeaders().getETag());
        assertThat(read(id).getResponseBody()).containsEntry(NUMBER, REWRITTEN);
    }

    @Test
    void shouldGiveEveryRewriteItsOwnEtag() {

        final String id = idOf(create(unique()));

        final String first = put(id, unique(), null).getResponseHeaders().getETag();
        final String second = put(id, unique(), null).getResponseHeaders().getETag();
        final String third = put(id, unique(), null).getResponseHeaders().getETag();

        assertThat(List.of(first, second, third)).as("two representations never share an ETag").doesNotHaveDuplicates();
    }

    @Test
    void shouldAnswerNotModifiedWhenTheCallerHoldsTheCurrentEtag() {

        final String id = idOf(create(unique()));
        final String etag = read(id).getResponseHeaders().getETag();

        client.get()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_NONE_MATCH, etag)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_MODIFIED);
    }

    @Test
    void shouldRefuseTheRewriteAndKeepTheRowWhenIfMatchNamesStaleVersion() {

        final String number = unique();
        final EntityExchangeResult<Map<String, Object>> created = create(number);
        final String id = idOf(created);
        final String stale = created.getResponseHeaders().getETag();
        put(id, REWRITTEN, null);

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.IF_MATCH, stale)
            .body(body("lost"))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);

        assertThat(read(id).getResponseBody()).as("the refused write left the row alone")
            .containsEntry(NUMBER, REWRITTEN);
    }

    @Test
    void shouldAcceptTheRewriteWhenIfMatchNamesTheCurrentVersionOnceOnly() {

        final EntityExchangeResult<Map<String, Object>> created = create(unique());
        final String id = idOf(created);
        final String current = created.getResponseHeaders().getETag();

        final EntityExchangeResult<Map<String, Object>> first = put(id, REWRITTEN, current);
        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.IF_MATCH, current)
            .body(body("second"))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);

        assertThat(first.getResponseHeaders().getETag()).isNotEqualTo(current);
        assertThat(read(id).getResponseBody()).as("only the first conditional write landed")
            .containsEntry(NUMBER, REWRITTEN);
    }

    @Test
    void shouldPatchOnlyWhileIfMatchNamesTheCurrentVersion() {

        final EntityExchangeResult<Map<String, Object>> created = create(unique());
        final String id = idOf(created);
        final String current = created.getResponseHeaders().getETag();

        client.patch()
            .uri(BY_ID, id)
            .contentType(MERGE_PATCH)
            .header(HttpHeaders.IF_MATCH, current)
            .body("{\"number\":\"patched\"}")
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .value(HttpHeaders.ETAG, etag -> assertThat(etag).isNotEqualTo(current));
        client.patch()
            .uri(BY_ID, id)
            .contentType(MERGE_PATCH)
            .header(HttpHeaders.IF_MATCH, current)
            .body("{\"number\":\"again\"}")
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);

        assertThat(read(id).getResponseBody()).containsEntry(NUMBER, "patched");
    }

    private EntityExchangeResult<Map<String, Object>> create(final String number) {

        return client.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body(number))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(JSON_OBJECT)
            .returnResult();
    }

    private EntityExchangeResult<Map<String, Object>> read(final String id) {

        return client.get().uri(BY_ID, id).exchange().expectStatus().isOk().expectBody(JSON_OBJECT).returnResult();
    }

    private EntityExchangeResult<Map<String, Object>> put(final String id, final String number, final String ifMatch) {

        final RestTestClient.RequestBodySpec request
            = client.put().uri(BY_ID, id).contentType(MediaType.APPLICATION_JSON);

        if (ifMatch != null) {

            request.header(HttpHeaders.IF_MATCH, ifMatch);
        }
        return request.body(body(number)).exchange().expectStatus().isOk().expectBody(JSON_OBJECT).returnResult();
    }

    private static String idOf(final EntityExchangeResult<Map<String, Object>> result) {

        final Map<String, Object> body = result.getResponseBody();
        assertThat(body).as("the response carries a representation").isNotNull();

        return String.valueOf(body.get(ID));
    }

    private static String body(final String number) {

        return "{\"number\":\"" + number + "\"}";
    }

    private static String unique() {

        return "waybill-" + UUID.randomUUID();
    }
}
