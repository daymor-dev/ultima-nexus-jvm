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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Functional test interface for the link lifecycle a
 * {@code @ManyToMany} relationship with {@code link = true} exposes as
 * sub-resource endpoints under
 * {@code {basePath}/{ownerId}/{relationship}}.
 *
 * <p>
 * The generated {@code MvcControllerLink} surface offers:
 * </p>
 * <ul>
 * <li>{@code PUT /{targetId}} — idempotent link, 204 No Content,</li>
 * <li>{@code DELETE /{targetId}} — unlink, 204 No Content,</li>
 * <li>{@code HEAD /{targetId}} — existence check, 200 when linked /
 * 404 when not,</li>
 * <li>{@code GET /count} — the current link count,</li>
 * <li>{@code GET} — the paginated linked collection.</li>
 * </ul>
 *
 * <p>
 * This suite drives the whole lifecycle through HTTP — no
 * relationship-specific join construction — so it generalises to any
 * link-capable relationship. Compose it alongside the read suite and
 * implement the three hooks supplying a persisted owner id, a persisted
 * target id, and the relationship path segment.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTRelationshipLinkTest {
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
 *     public String linkTargetIdPath() {
 *
 *         // persist a tag and return its id
 *         return targetId.toString();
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
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTRelationshipLinkTest extends FTTestBase {

    /** JSON path to the linked-collection page-content array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /** JSON path to the root scalar body (the {@code /count} endpoint returns a bare number). */
    String JSON_ROOT = "$";

    /**
     * Persists a relationship owner and returns its id as a path
     * segment.
     *
     * @return The owner's id path segment.
     */
    String linkOwnerIdPath();

    /**
     * Persists a relationship target and returns its id as a path
     * segment.
     *
     * @return The target's id path segment.
     */
    String linkTargetIdPath();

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

    private String targetPath(final String ownerId, final String targetId) {

        return collectionPath(ownerId) + "/" + targetId;
    }

    private String countPath(final String ownerId) {

        return collectionPath(ownerId) + "/count";
    }

    @Test
    @DisplayName("PUT /{ownerId}/{rel}/{targetId} links the target and the count, collection and HEAD reflect it")
    default void shouldLinkTargetAndReflectAcrossSubResources() {

        final String ownerId = linkOwnerIdPath();
        final String targetId = linkTargetIdPath();
        final HttpTestClient client = requestClient();

        client.put().uri(targetPath(ownerId, targetId)).exchange().expectStatus().isNoContent();

        client.head().uri(targetPath(ownerId, targetId)).exchange().expectStatus().isOk();
        client.get()
            .uri(countPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROOT)
            .isEqualTo(1);
        client.get()
            .uri(collectionPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(1);
    }

    @Test
    @DisplayName("DELETE /{ownerId}/{rel}/{targetId} unlinks the target and the count and HEAD reflect its removal")
    default void shouldUnlinkTargetAndReflectAcrossSubResources() {

        final String ownerId = linkOwnerIdPath();
        final String targetId = linkTargetIdPath();
        final HttpTestClient client = requestClient();

        client.put().uri(targetPath(ownerId, targetId)).exchange().expectStatus().isNoContent();
        client.delete().uri(targetPath(ownerId, targetId)).exchange().expectStatus().isNoContent();

        client.head().uri(targetPath(ownerId, targetId)).exchange().expectStatus().isNotFound();
        client.get()
            .uri(countPath(ownerId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROOT)
            .isEqualTo(0);
    }
}
