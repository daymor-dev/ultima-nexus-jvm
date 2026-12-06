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

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the reactive stack's DSL-JSON runtime can encode and decode the
 * framework's {@link StoredFile} listing entry, with and without a checksum.
 *
 * <p>
 * The record has two public constructors; DSL-JSON's reflective analysis
 * cannot pick between them, and the failure only surfaces as a 500 when an
 * attachment listing is written. A framework-level round trip catches it
 * before a downstream application does.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    StoredFile
 * @since  0.9.0
 */
class StoredFileDslJsonTest {

    /** Arbitrary recorded name. */
    private static final String FILENAME = "cover.png";

    /** Arbitrary recorded media type. */
    private static final String MEDIA_TYPE = "image/png";

    /** Arbitrary stored length used by the round-trip assertions. */
    private static final long SIZE = 1234L;

    /** Arbitrary lower-case hexadecimal digest. */
    private static final String CHECKSUM = "ab".repeat(32);

    @Test
    @DisplayName("A StoredFile with a checksum round-trips through DSL-JSON")
    void shouldRoundTripWhenChecksumIsPresent() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final StoredFile file = new StoredFile(UUID.randomUUID(), FILENAME, MEDIA_TYPE, SIZE, CHECKSUM);

        final byte[] json = serializer.serialize(file);

        assertThat(new String(json, StandardCharsets.UTF_8)).contains("\"checksum\":\"" + CHECKSUM + "\"");
        assertThat(serializer.deserialize(json, StoredFile.class)).isEqualTo(file);
    }

    @Test
    @DisplayName("A StoredFile without a checksum round-trips through DSL-JSON")
    void shouldRoundTripWhenChecksumIsAbsent() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final StoredFile file = new StoredFile(UUID.randomUUID(), FILENAME, MEDIA_TYPE, SIZE);

        final byte[] json = serializer.serialize(file);

        assertThat(serializer.deserialize(json, StoredFile.class)).isEqualTo(file);
        assertThat(serializer.deserialize(json, StoredFile.class).checksum()).isNull();
    }

    @Test
    @DisplayName("A StoredFile labelled with its owner round-trips, and one without writes no owner member")
    void shouldRoundTripTheOwnerOnlyWhenTheListingSpansOwners() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final StoredFile plain = new StoredFile(UUID.randomUUID(), FILENAME, MEDIA_TYPE, SIZE);
        final StoredFile owned = plain.ownedBy("42");

        final byte[] ownedJson = serializer.serialize(owned);

        assertThat(new String(ownedJson, StandardCharsets.UTF_8)).contains("\"ownerId\":\"42\"");
        assertThat(serializer.deserialize(ownedJson, StoredFile.class)).isEqualTo(owned);
        assertThat(new String(serializer.serialize(plain), StandardCharsets.UTF_8)).doesNotContain("ownerId");
    }
}
