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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

import com.dslplatform.json.Configuration;
import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.StringConverter;
import org.jspecify.annotations.Nullable;

/**
 * Registers a reader and a writer for {@link Instant} and {@link Duration},
 * discovered through {@code includeServiceLoader()}.
 *
 * <p>
 * DSL-JSON's runtime ships converters for {@code OffsetDateTime},
 * {@code LocalDate} and the other local types, but not for {@code Instant} or
 * {@code Duration}. A hand-written response record holding one of them failed
 * with {@code Failed to find serializer} on the first request that returned
 * it. Both are written as their ISO-8601 string ({@code 2026-10-11T08:15:30Z},
 * {@code PT1H30M}), the form Jackson's {@code java.time} support also uses
 * when timestamps are disabled.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavaTimeDslJsonConfiguration implements Configuration {

    // DSL-JSON declares Configuration#configure with the raw DslJson type; only a raw parameter overrides it.
    @Override
    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    public void configure(final DslJson json) {

        json.registerWriter(Instant.class,
            (JsonWriter.WriteObject<Instant>) JavaTimeDslJsonConfiguration::writeInstant);
        json.registerReader(Instant.class, (JsonReader.ReadObject<Instant>) JavaTimeDslJsonConfiguration::readInstant);
        json.registerWriter(Duration.class,
            (JsonWriter.WriteObject<Duration>) JavaTimeDslJsonConfiguration::writeDuration);
        json.registerReader(Duration.class,
            (JsonReader.ReadObject<Duration>) JavaTimeDslJsonConfiguration::readDuration);
    }

    private static void writeInstant(final JsonWriter writer, @Nullable final Instant instant) {

        if (instant == null) {

            writer.writeNull();
        } else {

            StringConverter.serializeNullable(instant.toString(), writer);
        }
    }

    private static @Nullable Instant readInstant(final JsonReader<?> reader) throws IOException {

        if (reader.wasNull()) {

            return null;
        }
        return Instant.parse(reader.readString());
    }

    private static void writeDuration(final JsonWriter writer, @Nullable final Duration duration) {

        if (duration == null) {

            writer.writeNull();
        } else {

            StringConverter.serializeNullable(duration.toString(), writer);
        }
    }

    private static @Nullable Duration readDuration(final JsonReader<?> reader) throws IOException {

        if (reader.wasNull()) {

            return null;
        }
        return Duration.parse(reader.readString());
    }
}
