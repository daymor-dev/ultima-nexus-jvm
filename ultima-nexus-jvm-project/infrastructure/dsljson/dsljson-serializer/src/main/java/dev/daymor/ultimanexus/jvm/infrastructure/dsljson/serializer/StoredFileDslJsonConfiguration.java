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
import java.util.UUID;

import com.dslplatform.json.Configuration;
import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.NumberConverter;
import com.dslplatform.json.StringConverter;
import com.dslplatform.json.UUIDConverter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;

/**
 * Registers a reader and a writer for {@link StoredFile}, discovered through
 * {@code includeServiceLoader()}.
 *
 * <p>
 * {@code StoredFile} keeps a four-argument convenience constructor beside its
 * canonical one. DSL-JSON's reflective analysis cannot choose between two
 * public constructors and reports {@code Failed to find serializer}, so the
 * attachment listing would answer 500. Explicit converters remove the
 * ambiguity without costing the record either constructor; the JSON shape is
 * the record's components: {@code id}, {@code filename}, {@code contentType},
 * {@code size} and {@code checksum} (null when none is recorded), then {@code ownerId} only when the
 * listing spans several owners.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    StoredFile
 * @since  0.9.0
 */
public final class StoredFileDslJsonConfiguration implements Configuration {

    /** The token that opens a JSON object. */
    private static final byte OBJECT_START = '{';

    // DSL-JSON declares Configuration#configure with the raw DslJson type; only a raw parameter overrides it.
    @Override
    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    public void configure(final DslJson json) {

        json.registerWriter(StoredFile.class,
            (JsonWriter.WriteObject<StoredFile>) StoredFileDslJsonConfiguration::write);
        json.registerReader(StoredFile.class, (JsonReader.ReadObject<StoredFile>) StoredFileDslJsonConfiguration::read);
    }

    private static void write(final JsonWriter writer, @Nullable final StoredFile file) {

        if (file == null) {

            writer.writeNull();
            return;
        }

        writer.writeAscii("{\"id\":");
        UUIDConverter.serialize(file.id(), writer);
        writer.writeAscii(",\"filename\":");
        StringConverter.serialize(file.filename(), writer);
        writer.writeAscii(",\"contentType\":");
        StringConverter.serialize(file.contentType(), writer);
        writer.writeAscii(",\"size\":");
        NumberConverter.serialize(file.size(), writer);
        writer.writeAscii(",\"checksum\":");
        StringConverter.serializeNullable(file.checksum(), writer);

        if (file.ownerId() != null) {

            writer.writeAscii(",\"ownerId\":");
            StringConverter.serialize(file.ownerId(), writer);
        }
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private static @Nullable StoredFile read(final JsonReader<?> reader) throws IOException {

        if (reader.wasNull()) {

            return null;
        }

        if (reader.last() != OBJECT_START) {

            throw reader.newParseError("Expecting '{' for a StoredFile");
        }

        final Members members = new Members();

        if (reader.getNextToken() != JsonWriter.OBJECT_END) {

            members.readFrom(reader);
        }

        return members.toStoredFile(reader);
    }

    /** The members of one JSON object, collected until the record can be built. */
    private static final class Members {

        /** The attachment's identity. */
        private @Nullable UUID id;

        /** The recorded name. */
        private @Nullable String filename;

        /** The recorded media type. */
        private @Nullable String contentType;

        /** The stored length in bytes. */
        private long size;

        /** The SHA-256 of the stored bytes, when recorded. */
        private @Nullable String checksum;

        /** The owner's id, when the listing spans several owners. */
        private @Nullable String ownerId;

        void readFrom(final JsonReader<?> reader) throws IOException {

            readMember(reader, reader.readKey());

            while (reader.getNextToken() == ',') {

                reader.getNextToken();
                readMember(reader, reader.readKey());
            }

            reader.checkObjectEnd();
        }

        private void readChecksum(final JsonReader<?> reader) throws IOException {

            if (!reader.wasNull()) {

                checksum = StringConverter.deserialize(reader);
            }
        }

        private void readOwnerId(final JsonReader<?> reader) throws IOException {

            if (!reader.wasNull()) {

                ownerId = StringConverter.deserialize(reader);
            }
        }

        private void readMember(final JsonReader<?> reader, final String key) throws IOException {

            switch (key) {

                case "id" -> id = UUIDConverter.deserialize(reader);
                case "filename" -> filename = StringConverter.deserialize(reader);
                case "contentType" -> contentType = StringConverter.deserialize(reader);
                case "size" -> size = NumberConverter.deserializeLong(reader);
                case "checksum" -> readChecksum(reader);
                case "ownerId" -> readOwnerId(reader);
                default -> reader.skip();
            }
        }

        StoredFile toStoredFile(final JsonReader<?> reader) throws IOException {

            if (id == null || filename == null || contentType == null) {

                throw reader.newParseError("A StoredFile needs id, filename and contentType");
            }

            return new StoredFile(id, filename, contentType, size, checksum, ownerId);
        }
    }
}
