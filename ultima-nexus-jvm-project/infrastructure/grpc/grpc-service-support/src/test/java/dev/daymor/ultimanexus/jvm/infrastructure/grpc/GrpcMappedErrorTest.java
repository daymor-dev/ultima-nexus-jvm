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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a gRPC client receives the status nearest to the HTTP status an {@link ErrorMapping} prescribes, the mapped
 * code in the trailer and the mapped wording, never the exception's own message.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcMappedErrorTest {

    /** The status of the plain exception's mapping. */
    private static final int UNPROCESSABLE = 422;

    /** The status of the framework exception's mapping. */
    private static final int NOT_FOUND = 404;

    /** A status with no closer gRPC code. */
    private static final int TEAPOT = 418;

    /** The code of the plain exception's mapping. */
    private static final String CODE = "no_matching_tracks";

    /** The wording of the plain exception's mapping. */
    private static final String WORDING = "No tracks matched.";

    /** What the plain exception carries and must not leak. */
    private static final String INTERNAL = "jdbc:postgresql://db-3/tracks refused";

    @Test
    void shouldAnswerTheNearestStatusWithTheMappedCodeAndWording() {

        final StatusRuntimeException error = GrpcErrorMapper.toStatusException(new NoMatch());

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION);
        assertThat(error.getStatus().getDescription()).isEqualTo(WORDING).doesNotContain("jdbc");
        assertThat(error.getTrailers().get(GrpcErrorMapper.CODE_KEY)).isEqualTo(CODE);
    }

    @Test
    void shouldPreferTheMappingWhenFrameworkExceptionIsMapped() {

        final StatusRuntimeException error = GrpcErrorMapper.toStatusException(new Missing());

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
        assertThat(error.getTrailers().get(GrpcErrorMapper.CODE_KEY)).isEqualTo("missing_thing");
    }

    @Test
    void shouldAnswerInvalidArgumentWhenTheClientStatusHasNoCloserCode() {

        final StatusRuntimeException error = GrpcErrorMapper.toStatusException(new Teapot());

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @ErrorMapping(status = UNPROCESSABLE, code = CODE, message = WORDING)
    private static final class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super(INTERNAL);
        }
    }

    @ErrorMapping(status = NOT_FOUND, code = "missing_thing")
    private static final class Missing extends BaseException {

        private static final long serialVersionUID = 1L;

        Missing() {

            super("ignored", "The thing is not here.");
        }
    }

    @ErrorMapping(status = TEAPOT, code = "teapot")
    private static final class Teapot extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }
}
