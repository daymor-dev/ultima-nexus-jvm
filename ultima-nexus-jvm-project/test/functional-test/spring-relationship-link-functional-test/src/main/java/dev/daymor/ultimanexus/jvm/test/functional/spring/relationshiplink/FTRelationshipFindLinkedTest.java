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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiplink;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Functional test interface for the find-linked and count
 * sub-resources a {@code @ManyToMany} relationship with
 * {@code generate = {LINK, FIND, COUNT}} exposes under
 * {@code {basePath}/{ownerId}/{relationship}}.
 *
 * <p>
 * The generated {@code MvcControllerLink} read surface offers:
 * </p>
 * <ul>
 * <li>{@code GET} — the paginated linked collection (framework
 * {@code Page} shape: {@code $.content[]} / {@code $.pageRequest}),
 * honouring the same {@code ?page=&size=&sort=&cursor=} query
 * parameters as the regular paginated read chain,</li>
 * <li>{@code GET /count} — the current link count as a bare
 * number.</li>
 * </ul>
 *
 * <p>
 * Both endpoints route the request through the target entity's
 * filtered repository using an {@code EXISTS}-subquery
 * {@code Specification}, so the find and the count are each
 * satisfied by a single prepared statement (no N+1). This suite
 * seeds the links through the public {@code PUT} link API — the
 * same path a real client uses — rather than persisting join rows
 * directly, so it exercises the whole linked-read contract
 * end-to-end. It reuses the three {@link FTRelationshipLinkTest}
 * hooks and adds {@link #linkTargetIdPaths(int)} to persist a batch
 * of distinct targets.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTRelationshipFindLinkedTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String linkOwnerIdPath() {
 *
 *         // persist a company and return its id
 *         return ownerId.toString();
 *     }
 *
 *     @Override
 *     public List<String> linkTargetIdPaths(int count) {
 *
 *         // persist count distinct tags and return their ids
 *         return targetIds;
 *     }
 *
 *     @Override
 *     public String linkRelationshipSegment() {
 *
 *         return "tags";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTRelationshipLinkTest
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTRelationshipFindLinkedTest extends FTTestBase {

    /** JSON path to the linked-collection page-content array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /** JSON path to the echoed {@code pageRequest.page}. */
    String JSON_PAGE_NUMBER = "$.pageRequest.page";

    /** JSON path to the echoed {@code pageRequest.size}. */
    String JSON_PAGE_SIZE = "$.pageRequest.size";

    /** JSON path to the root scalar body (the {@code /count} endpoint returns a bare number). */
    String JSON_ROOT = "$";

    /** Number of targets the multi-link scenarios link to the owner. */
    int LINKED_TARGET_COUNT = 3;

    /** Page size used by the pagination scenario (strictly less than {@link #LINKED_TARGET_COUNT}). */
    int PAGE_SIZE = 2;

    /** First page number on the wire (1-indexed in the framework convention). */
    int FIRST_PAGE = 1;

    /**
     * Persists a relationship owner and returns its id as a path
     * segment.
     *
     * @return The owner's id path segment.
     */
    String linkOwnerIdPath();

    /**
     * Persists {@code count} distinct relationship targets and
     * returns their ids as path segments.
     *
     * @param  count the number of targets to persist
     * @return       the persisted targets' id path segments
     */
    List<String> linkTargetIdPaths(int count);

    /**
     * Returns the relationship path segment exposed under the owner
     * (for example {@code "tags"}).
     *
     * @return The relationship path segment.
     */
    String linkRelationshipSegment();

    private String collectionPath(final String ownerId) {

        return getBasePath() + "/" + ownerId + "/" + linkRelationshipSegment();
    }

    private String countPath(final String ownerId) {

        return collectionPath(ownerId) + "/count";
    }

    private void linkAll(final HttpTestClient client, final String ownerId, final List<String> targetIds) {

        for (final String targetId: targetIds) {

            client.put().uri(collectionPath(ownerId) + "/" + targetId).exchange().expectStatus().isNoContent();
        }
    }

    @Test
    @DisplayName("GET /{ownerId}/{rel} returns every linked target when no pagination parameters are supplied")
    default void shouldReturnAllLinkedTargetsWhenNoPaginationSupplied() {

        final String ownerId = linkOwnerIdPath();
        final HttpTestClient client = requestClient();
        linkAll(client, ownerId, linkTargetIdPaths(LINKED_TARGET_COUNT));

        client.get()
            .uri(collectionPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(LINKED_TARGET_COUNT);
    }

    @Test
    @DisplayName("GET /{ownerId}/{rel}?page=&size= honours the framework pagination parameters")
    default void shouldHonourPageAndSizeWhenPaginatingLinkedTargets() {

        final String ownerId = linkOwnerIdPath();
        final HttpTestClient client = requestClient();
        linkAll(client, ownerId, linkTargetIdPaths(LINKED_TARGET_COUNT));

        client.get()
            .uri(builder -> builder.path(collectionPath(ownerId))
                .queryParam("page", FIRST_PAGE)
                .queryParam("size", PAGE_SIZE)
                .build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(PAGE_SIZE)
            .jsonPath(JSON_PAGE_NUMBER)
            .isEqualTo(FIRST_PAGE)
            .jsonPath(JSON_PAGE_SIZE)
            .isEqualTo(PAGE_SIZE);
    }

    @Test
    @DisplayName("GET /{ownerId}/{rel}?cursor=true returns the linked targets in cursor mode")
    default void shouldReturnLinkedTargetsInCursorMode() {

        final String ownerId = linkOwnerIdPath();
        final HttpTestClient client = requestClient();
        linkAll(client, ownerId, linkTargetIdPaths(LINKED_TARGET_COUNT));

        client.get()
            .uri(builder -> builder.path(collectionPath(ownerId)).queryParam("cursor", "true").build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(LINKED_TARGET_COUNT);
    }

    @Test
    @DisplayName("GET /{ownerId}/{rel}/count returns the total number of linked targets")
    default void shouldReturnTotalLinkedCountWhenOwnerHasLinks() {

        final String ownerId = linkOwnerIdPath();
        final HttpTestClient client = requestClient();
        linkAll(client, ownerId, linkTargetIdPaths(LINKED_TARGET_COUNT));

        client.get()
            .uri(countPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROOT)
            .isEqualTo(LINKED_TARGET_COUNT);
    }

    @Test
    @DisplayName("GET /{ownerId}/{rel}/count returns zero when the owner has no links")
    default void shouldReturnZeroLinkedCountWhenOwnerHasNoLinks() {

        final String ownerId = linkOwnerIdPath();

        requestClient().get()
            .uri(countPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROOT)
            .isEqualTo(0);
    }
}
