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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.crypto;

import java.nio.ByteBuffer;
import java.time.Instant;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import org.jspecify.annotations.Nullable;

/**
 * JPA {@link AttributeConverter} that transparently encrypts
 * {@link Instant} entity attributes at rest using AES-GCM.
 *
 * <p>
 * The {@code Instant} is packed as two {@code long}s (epoch
 * seconds + nanosecond adjustment) into a 16-byte buffer so that
 * sub-second precision round-trips cleanly. Encoded payload is an
 * IV-prefixed Base64 string.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Audit(@Nullable UUID id, @Convert(converter = EncryptedInstantConverter.class) Instant recordedAt) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Converter
public class EncryptedInstantConverter implements AttributeConverter<@Nullable Instant, @Nullable String> {

    /** The binary payload size: epochSeconds (8) + nanos (4 as long-padded to 8). */
    private static final int INSTANT_BYTE_LENGTH = 16;

    @Override
    public @Nullable String convertToDatabaseColumn(final @Nullable Instant attribute) {

        if (attribute == null) {

            return null;
        }
        final ByteBuffer buffer = ByteBuffer.allocate(INSTANT_BYTE_LENGTH);
        buffer.putLong(attribute.getEpochSecond());
        buffer.putLong(attribute.getNano());
        return CryptoKeyHolder.require().encrypt(buffer.array());
    }

    @Override
    public @Nullable Instant convertToEntityAttribute(final @Nullable String dbData) {

        if (dbData == null) {

            return null;
        }
        final byte[] bytes = CryptoKeyHolder.require().decrypt(dbData);

        if (bytes.length != INSTANT_BYTE_LENGTH) {

            throw new IllegalStateException("Decrypted Instant payload must be 16 bytes; got " + bytes.length);
        }
        final ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return Instant.ofEpochSecond(buffer.getLong(), buffer.getLong());
    }
}
