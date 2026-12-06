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

import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * The single source of truth for the deterministic scalar sample values
 * the generated test artefacts use.
 *
 * <p>
 * The test-data builder (which persists rows), the functional-test request
 * bodies (which travel over the wire), and the business-key lookup values
 * (which resolve a persisted row) must all agree on the exact same value
 * for a given field — otherwise a round trip through an immutable mapping
 * (a Hibernate {@code @NaturalId}, for instance) fails when one artefact
 * writes {@code "Sample Code"} and another reads {@code "Sample code"}.
 * Centralising the sample value here makes that drift impossible.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SampleValues {

    /** The {@code String}-sample prefix; completed with the capitalised field name. */
    private static final String STRING_PREFIX = "Sample ";

    /** The {@code java.time} package. */
    private static final String JAVA_TIME = "java.time";

    /**
     * Fixed sample date, rendered as a literal rather than read from the clock.
     *
     * <p>
     * A sample that called {@code now()} would differ on every run, so a test asserting on the field
     * it fills could pass and fail without the code changing. Far enough in the past to satisfy a
     * {@code @Past} constraint, recent enough to look like real data.
     * </p>
     */
    private static final String SAMPLE_DATE = "2020-01-02";

    /** Time-of-day half of {@link #SAMPLE_DATE}. */
    private static final String SAMPLE_TIME = "03:04:05";

    /** Offset applied to the offset-carrying temporal types. */
    private static final String SAMPLE_OFFSET = "Z";

    /** Sample duration, as the ISO-8601 text {@code Duration.parse} accepts. */
    private static final String SAMPLE_DURATION = "PT1M40S";

    /**
     * The {@code java.time} types that can be sampled, each mapped to its ISO-8601 text.
     *
     * <p>
     * The text doubles as the JSON string a request body carries and as the argument to the type's
     * own {@code parse}, so a generated body and a generated entity agree on the value by
     * construction rather than by two generators happening to choose the same one.
     * </p>
     *
     * <p>
     * {@code java.time.Instant} is sampled like the others. A required instant column refuses a row
     * whose instant is unset, so a fixture without one fails on the very constraint the schema
     * declares. An application serialising through DSL-JSON, which has no reader or writer for
     * {@code Instant}, cannot declare such a field at all, so the sample never reaches it.
     * </p>
     */
    private static final Map<TypeName,
        String> TEMPORAL_TEXT = Map.of(ClassName.get(JAVA_TIME, "LocalDate"), SAMPLE_DATE,
            ClassName.get(JAVA_TIME, "LocalTime"), SAMPLE_TIME, ClassName.get(JAVA_TIME, "LocalDateTime"),
            SAMPLE_DATE + "T" + SAMPLE_TIME, ClassName.get(JAVA_TIME, "OffsetDateTime"),
            SAMPLE_DATE + "T" + SAMPLE_TIME + SAMPLE_OFFSET, ClassName.get(JAVA_TIME, "OffsetTime"),
            SAMPLE_TIME + SAMPLE_OFFSET, ClassName.get(JAVA_TIME, "ZonedDateTime"),
            SAMPLE_DATE + "T" + SAMPLE_TIME + SAMPLE_OFFSET, ClassName.get(JAVA_TIME, "Instant"),
            SAMPLE_DATE + "T" + SAMPLE_TIME + SAMPLE_OFFSET, ClassName.get(JAVA_TIME, "Duration"), SAMPLE_DURATION);

    /** The {@code java.util.UUID} type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /**
     * Fixed sample identifier for a non-key {@code UUID} field, in the text form {@code UUID.fromString}
     * reads and a JSON body carries.
     */
    private static final String SAMPLE_UUID = "00000000-0000-4000-8000-000000000001";

    private SampleValues() {

        // Not instantiable
    }

    /**
     * Returns the deterministic {@code String} sample value for a field —
     * {@code "Sample <CapitalisedField>"} — shared by the builder, the
     * request body, and the business-key lookup.
     *
     * @param  fieldName the field name.
     * @return           the sample value.
     */
    public static String forStringField(final String fieldName) {

        return STRING_PREFIX + NamingConventions.capitalize(fieldName);
    }

    /**
     * Returns the ISO-8601 text sampling the given {@code java.time} type.
     *
     * @param  type the declared property type
     * @return      the sample text, or {@code null} when the type is not a sampled temporal
     */
    public static @Nullable String forTemporalType(final TypeName type) {

        return TEMPORAL_TEXT.get(type);
    }

    /**
     * Returns the text sampling a non-key {@code UUID} field.
     *
     * <p>
     * A required {@code UUID} column refuses a row or a create that leaves it
     * out, just like a required temporal; the builder and the request body
     * read the same text, so the two agree on the value.
     * </p>
     *
     * @param  type the declared property type
     * @return      the sample text, or {@code null} when the type is not a
     *              {@code UUID}
     */
    public static @Nullable String forUuidType(final TypeName type) {

        if (!UUID_TYPE.equals(type)) {

            return null;
        }
        return SAMPLE_UUID;
    }
}
