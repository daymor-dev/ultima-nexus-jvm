/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlError;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlErrorType;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a GraphQL field answers the error type nearest to the HTTP status an {@link ErrorMapping} prescribes, with the
 * mapped code as an extension and the mapped wording, never the exception's own message.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlMappedErrorTest {

    /** The status of the plain exception's mapping. */
    private static final int UNPROCESSABLE = 422;

    /** The code of the plain exception's mapping. */
    private static final String CODE = "no_matching_tracks";

    /** The wording of the plain exception's mapping. */
    private static final String WORDING = "No tracks matched.";

    /** What the plain exception carries and must not leak. */
    private static final String INTERNAL = "jdbc:postgresql://db-3/tracks refused";

    @Test
    void shouldAnswerTheNearestTypeWithTheMappedCodeAndWording() {

        final GraphQlError error = GraphQlErrorMapper.toError(new NoMatch());

        assertThat(error.type()).isEqualTo(GraphQlErrorType.CONFLICT);
        assertThat(error.message()).isEqualTo(WORDING).doesNotContain("jdbc");
        assertThat(error.extensions()).containsEntry(GraphQlErrorMapper.CODE_EXTENSION, CODE);
    }

    @ErrorMapping(status = UNPROCESSABLE, code = CODE, message = WORDING)
    private static final class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super(INTERNAL);
        }
    }
}
