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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ProblemDetailDslJsonCustomizer} registration of
 * {@link ProblemDetail} readers and writers with DSL-JSON.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemDetailDslJsonCustomizerTest {

    /** The URI string for the default problem type. */
    private static final String ABOUT_BLANK = "about:blank";

    /** The title of the not-found problem the tests exchange. */
    private static final String NOT_FOUND_TITLE = "Not Found";

    @Nested
    class CustomizeTests {

        @Test
        void shouldRegisterReaderAndWriter() throws IOException {

            // Arrange
            final DslJson<Object> dslJson = new DslJson<>(Settings.withRuntime());
            final ProblemDetailDslJsonCustomizer customizer = new ProblemDetailDslJsonCustomizer();

            // Act
            customizer.customize(dslJson);

            // Assert — verify writer is registered
            final ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
            problem.setType(URI.create(ABOUT_BLANK));
            problem.setTitle(NOT_FOUND_TITLE);
            final ByteArrayOutputStream os = new ByteArrayOutputStream();
            dslJson.serialize(problem, os);
            final String json = os.toString(StandardCharsets.UTF_8);
            assertThat(json).contains("\"type\":\"about:blank\"");

            // Assert — verify reader is registered
            final byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            final ProblemDetail result = dslJson.deserialize(ProblemDetail.class, bytes, bytes.length);
            assertThat(result).isNotNull();
            assertThat(result.getType()).isEqualTo(URI.create(ABOUT_BLANK));
        }

        @Test
        void shouldWriteValidJsonWhenTypeIsAbsent() throws IOException {

            // Arrange — Spring leaves `type` unset for the default about:blank, which is the shape
            // every framework error body actually has.
            final DslJson<Object> dslJson = new DslJson<>(Settings.withRuntime());
            new ProblemDetailDslJsonCustomizer().customize(dslJson);
            final ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
            problem.setTitle(NOT_FOUND_TITLE);
            problem.setDetail("Track not found");

            // Act
            final ByteArrayOutputStream os = new ByteArrayOutputStream();
            dslJson.serialize(problem, os);
            final String json = os.toString(StandardCharsets.UTF_8);

            // Assert — a leading separator before the first member makes the body unparseable.
            assertThat(json).doesNotContain("{,").startsWith("{\"title\":");
            final byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            final ProblemDetail result = dslJson.deserialize(ProblemDetail.class, bytes, bytes.length);
            assertThat(result).isNotNull();
            assertThat(result.getTitle()).isEqualTo(NOT_FOUND_TITLE);
            assertThat(result.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        }
    }
}
