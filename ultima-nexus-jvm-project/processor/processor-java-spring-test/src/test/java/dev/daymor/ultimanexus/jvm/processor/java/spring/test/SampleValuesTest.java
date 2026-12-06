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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Unit tests for {@link SampleValues}, covering the temporal samples shared by
 * the generated entity builders and the generated request bodies.
 *
 * <p>
 * The sample text is the single source both read, so an assertion that it
 * round-trips through the type's own {@code parse} is what keeps a generated
 * request and a generated entity agreeing on the same value.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SampleValuesTest {

    /** The {@code java.time} package. */
    private static final String JAVA_TIME = "java.time";

    /** Each sampled temporal type, paired with the parser that must accept its sample. */
    private static final List<TemporalCase> CASES = List.of(new TemporalCase("LocalDate", LocalDate::parse),
        new TemporalCase("LocalTime", LocalTime::parse), new TemporalCase("LocalDateTime", LocalDateTime::parse),
        new TemporalCase("OffsetDateTime", OffsetDateTime::parse), new TemporalCase("OffsetTime", OffsetTime::parse),
        new TemporalCase("ZonedDateTime", ZonedDateTime::parse), new TemporalCase("Instant", Instant::parse),
        new TemporalCase("Duration", Duration::parse));

    @Test
    void shouldSampleEveryTemporalTypeWithTextItsOwnParserAccepts() {

        assertThat(CASES).allSatisfy(temporalCase -> {

            final String sample = SampleValues.forTemporalType(temporalCase.type());

            assertThat(sample)
                .as("%s must be sampled: a non-null column of that type is rejected by "
                    + "the database when the generated body and builder both leave it out", temporalCase.simpleName())
                .isNotNull();
            assertThatCode(() -> temporalCase.parser().apply(sample))
                .as("the generated entity parses this exact text, so an unparseable sample would emit "
                    + "code that does not compile or does not run")
                .doesNotThrowAnyException();
        });
    }

    @Test
    void shouldNotSampleNonTemporalTypes() {

        assertThat(SampleValues.forTemporalType(ClassName.get(String.class))).isNull();
    }

    private record TemporalCase(String simpleName, Function<String, ?> parser) {

        private TypeName type() {

            return ClassName.get(JAVA_TIME, simpleName);
        }
    }
}
