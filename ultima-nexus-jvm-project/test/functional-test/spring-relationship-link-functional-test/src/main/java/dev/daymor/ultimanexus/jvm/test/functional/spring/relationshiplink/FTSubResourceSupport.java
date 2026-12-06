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

import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpSeededIds;

/**
 * The seeding hooks and paths shared by the suites exercising a child's rows
 * served under its parent's path — {@code {parents}/{parentId}/{children}}.
 *
 * <p>
 * Children are seeded through the child's own create endpoint, naming their
 * parent in the body the way a client would, so the suites exercise the write
 * path that stores the reference as well as the read that correlates by it.
 * Every scenario seeds fresh parents: the application context is shared by the
 * whole class, and a parent no other test used is what makes an exact count
 * assertable.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTSubResourceListTest {
 *
 *     public String subResourceParentBasePath() {
 *
 *         return "/api/shelves";
 *     }
 *
 *     public String subResourceParentIdPath() {
 *
 *         // persist a shelf and return its id
 *         return shelfId.toString();
 *     }
 *
 *     public String subResourceParentField() {
 *
 *         return "shelf";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceListTest
 * @see    FTSubResourceCountTest
 * @see    FTSubResourceCreateTest
 * @since  0.9.0
 */
public interface FTSubResourceSupport extends FTTestBase {

    /** A create body carrying no member at all, which the parent reference is then the only member of. */
    String EMPTY_BODY = "{}";

    /**
     * Returns the parent collection's path, below the API prefix.
     *
     * @return the parent base path, for example {@code /api/shelves}.
     */
    String subResourceParentBasePath();

    /**
     * Persists a parent and returns its id as a path segment.
     *
     * @return the new parent's id.
     */
    String subResourceParentIdPath();

    /**
     * Returns the child's field naming its parent.
     *
     * @return the reference field, for example {@code shelf}.
     */
    String subResourceParentField();

    /**
     * Returns a valid child create body that names no parent.
     *
     * @return the JSON body.
     */
    String getValidInputJson();

    /**
     * Returns the collection of one parent's children.
     *
     * @param  parentId the parent's id.
     * @return          the sub-resource path.
     */
    default String subResourcePath(final String parentId) {

        return subResourceParentBasePath() + '/' + parentId + getBasePath().substring(getBasePath().lastIndexOf('/'));
    }

    /**
     * Returns whether children are seeded through the create under the parent's
     * path rather than the child's own create.
     *
     * <p>
     * A store whose row leaves a lazily loaded parent out of its JSON in both
     * directions cannot take it in the body, so its children can only be filed
     * under a parent through the create that takes the parent from the path.
     * </p>
     *
     * @return {@code true} to seed under the parent's path; {@code false} by
     *         default.
     */
    default boolean seedsUnderParentPath() {

        return false;
    }

    /**
     * Creates a child under the given parent: through the child's own create
     * endpoint, the parent named in the body, or through the create under the
     * parent's path when {@link #seedsUnderParentPath()} says so.
     *
     * @param  parentId the parent's id.
     * @return          the new child's id.
     */
    default String seedChildUnder(final String parentId) {

        if (seedsUnderParentPath()) {

            return HttpSeededIds.readIdPath(requestClient().post()
                .uri(subResourcePath(parentId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(getValidInputJson())
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody()
                .returnResult()
                .getResponseBodyContent());
        }
        final String body = bodyNamingParent(parentId);
        final byte[] created = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return HttpSeededIds.readIdPath(created);
    }

    /**
     * Returns the valid create body with the parent named in it as
     * {@code {"id": "..."}}, the reference a client sends.
     *
     * @param  parentId the parent's id.
     * @return          the JSON body.
     */
    default String bodyNamingParent(final String parentId) {

        final String valid = getValidInputJson();
        final String reference = "\"" + subResourceParentField() + "\":{\"id\":\"" + parentId + "\"}";

        if (EMPTY_BODY.equals(valid.strip())) {

            return '{' + reference + '}';
        }
        // After the body's own members: when the body already names a parent, as it must for an entity owned
        // through one, the last member of a repeated name is the one the server reads.
        final String members = valid.strip();

        return members.substring(0, members.length() - 1) + ',' + reference + '}';
    }
}
