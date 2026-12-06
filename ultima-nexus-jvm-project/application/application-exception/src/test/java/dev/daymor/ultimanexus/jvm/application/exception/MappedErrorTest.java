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

package dev.daymor.ultimanexus.jvm.application.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link MappedError} reads {@link ErrorMapping} from an exception class, keeps the exception's own message out
 * of the answer unless the exception is a framework one, and ignores a mapping a transport could not carry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappedErrorTest {

    /** A status. */
    private static final int UNPROCESSABLE = 422;

    /** A status. */
    private static final int CONFLICT = 409;

    /** A status. */
    private static final int NOT_FOUND = 404;

    /** A status that is not an error. */
    private static final int OK = 200;

    /** A status. */
    private static final int BAD_REQUEST = 400;

    /** The framework exception's own message. */
    private static final String HERE = "The thing is not here.";

    /** The code of a mapping the framework answers. */
    private static final String MISSING_CODE = "missing_thing";

    /** The code the mapped test exceptions answer under. */
    private static final String CODE = "no_matching_tracks";

    /** The wording the annotation supplies. */
    private static final String WORDING = "No tracks matched this request.";

    /** What the exceptions carry in their own message, which must not leave. */
    private static final String INTERNAL = "SELECT * FROM track WHERE id = 7 failed on host db-3";

    @Test
    void shouldReadStatusCodeAndWordingWhenTheClassIsAnnotated() {

        final MappedError mapped = MappedError.of(new NoMatch()).orElseThrow();

        assertThat(mapped.status()).isEqualTo(UNPROCESSABLE);
        assertThat(mapped.code()).isEqualTo(CODE);
        assertThat(mapped.message()).isEqualTo(WORDING);
    }

    @Test
    void shouldNeverUseTheExceptionMessageWhenNoWordingIsGiven() {

        final MappedError mapped = MappedError.of(new WithoutWording()).orElseThrow();

        assertThat(mapped.message()).isEqualTo(MappedError.DEFAULT_MESSAGE).doesNotContain("SELECT");
    }

    @Test
    void shouldInheritTheMappingWhenSubclassIsThrown() {

        assertThat(MappedError.of(new Specialised()))
            .hasValueSatisfying(mapped -> assertThat(mapped.code()).isEqualTo(CODE));
    }

    @Test
    void shouldKeepTheMessageOfFrameworkExceptionWhenNoWordingIsGiven() {

        final MappedError mapped = MappedError.of(new Missing()).orElseThrow();

        assertThat(mapped.status()).isEqualTo(NOT_FOUND);
        assertThat(mapped.code()).isEqualTo(MISSING_CODE);
        assertThat(mapped.message()).isEqualTo(HERE);
    }

    @Test
    void shouldBeEmptyWhenTheClassIsNotAnnotated() {

        assertThat(MappedError.of(new IllegalStateException(INTERNAL))).isEmpty();
    }

    @Test
    void shouldBeEmptyWhenTheStatusIsNotAnErrorStatus() {

        assertThat(MappedError.of(new NotAnError())).isEmpty();
    }

    @Test
    void shouldBeEmptyWhenTheCodeCannotTravelInHeader() {

        assertThat(MappedError.of(new BadCode())).isEmpty();
    }

    @ErrorMapping(status = UNPROCESSABLE, code = CODE, message = WORDING)
    static class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super(INTERNAL);
        }
    }

    @ErrorMapping(status = CONFLICT, code = CODE)
    static class WithoutWording extends RuntimeException {

        private static final long serialVersionUID = 1L;

        WithoutWording() {

            super(INTERNAL);
        }
    }

    static class Specialised extends NoMatch {

        private static final long serialVersionUID = 1L;
    }

    @ErrorMapping(status = NOT_FOUND, code = MISSING_CODE)
    static class Missing extends BaseException {

        private static final long serialVersionUID = 1L;

        Missing() {

            super("ignored_code", HERE);
        }
    }

    @ErrorMapping(status = OK, code = CODE)
    static class NotAnError extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }

    @ErrorMapping(status = BAD_REQUEST, code = "bad code with spaces")
    static class BadCode extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }
}
