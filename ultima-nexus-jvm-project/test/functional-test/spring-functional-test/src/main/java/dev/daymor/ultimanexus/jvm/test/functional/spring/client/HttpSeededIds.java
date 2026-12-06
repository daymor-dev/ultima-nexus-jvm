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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;

/**
 * Reads back the identifier an application assigned to an entity it just created.
 *
 * <p>
 * A test that cannot write to the store directly — a reactive entity's rows live behind R2DBC — seeds
 * by calling the application's own {@code POST} and then needs the new id to address the row. The id
 * is the one field every created entity's response carries, so it is read from the raw body rather
 * than by binding the whole response to a type the test does not otherwise need.
 * </p>
 *
 * {@snippet :
 *
 * final byte[] body = requestClient().post()
 *     .uri(getBasePath())
 *     .contentType(MediaType.APPLICATION_JSON)
 *     .body(getValidInputJson())
 *     .exchange()
 *     .expectStatus()
 *     .is2xxSuccessful()
 *     .expectBody()
 *     .returnResult()
 *     .getResponseBodyContent();
 *
 * final String idPath = HttpSeededIds.readIdPath(body);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HttpSeededIds {

    /**
     * The created entity's own {@code id}: the top-level member, never one of a related row the
     * response embeds — a serializer may write that one first.
     */
    private static final String ID_PATH = "$.id";

    private HttpSeededIds() {

        // Not instantiable
    }

    /**
     * Reads the id found at a JSON path of a create response, for a response
     * that wraps the rows it stored rather than being one.
     *
     * {@snippet :
     *
     * String parent = HttpSeededIds.readIdPath(body, "$.playlist.id");
     * }
     *
     * @param  responseBody          the raw response body
     * @param  jsonPath              where the id sits in it, for example {@code $.playlist.id}
     * @return                       the id found there, rendered as a path segment
     * @throws IllegalStateException when the body holds nothing at that path
     */
    public static String readIdPath(final byte[] responseBody, final String jsonPath) {

        final String body = new String(responseBody, StandardCharsets.UTF_8);

        try {

            return String.valueOf(JsonPath.<Object>read(body, jsonPath));
        } catch (final PathNotFoundException missing) {

            throw new IllegalStateException("The create response carried no id at " + jsonPath + ": " + body, missing);
        }
    }

    /**
     * Returns the identifier the application assigned, ready to append to a path.
     *
     * {@snippet :
     *
     * final String idPath = HttpSeededIds.readIdPath(responseBody);
     * }
     *
     * @param  responseBody          The raw body of the create response.
     * @return                       The created entity's id.
     * @throws IllegalStateException When the response carried no {@code id}, which means the
     *                               application did not create the entity the test asked for.
     */
    public static String readIdPath(final byte[] responseBody) {

        final String body = new String(responseBody, StandardCharsets.UTF_8);

        try {

            return String.valueOf(JsonPath.<Object>read(body, ID_PATH));
        } catch (final PathNotFoundException missing) {

            throw new IllegalStateException("The create response carried no id to seed from: " + body, missing);
        }
    }
}
