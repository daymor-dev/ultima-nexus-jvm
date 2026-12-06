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
import java.util.UUID;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import org.jspecify.annotations.Nullable;

/**
 * JPA {@link AttributeConverter} that transparently encrypts
 * {@link UUID} entity attributes at rest using AES-GCM.
 *
 * <p>
 * The UUID's 128 bits are packed into a 16-byte array and passed
 * through {@link AesGcmCipher}. The resulting IV-prefixed Base64
 * string is stored in a text column.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Account(@Nullable UUID id, @Convert(converter = EncryptedUuidConverter.class) UUID externalId) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Converter
public class EncryptedUuidConverter implements AttributeConverter<@Nullable UUID, @Nullable String> {

    /** The number of bytes in a UUID's binary form. */
    private static final int UUID_BYTE_LENGTH = 16;

    @Override
    public @Nullable String convertToDatabaseColumn(final @Nullable UUID attribute) {

        if (attribute == null) {

            return null;
        }
        final ByteBuffer buffer = ByteBuffer.allocate(UUID_BYTE_LENGTH);
        buffer.putLong(attribute.getMostSignificantBits());
        buffer.putLong(attribute.getLeastSignificantBits());
        return CryptoKeyHolder.require().encrypt(buffer.array());
    }

    @Override
    public @Nullable UUID convertToEntityAttribute(final @Nullable String dbData) {

        if (dbData == null) {

            return null;
        }
        final byte[] bytes = CryptoKeyHolder.require().decrypt(dbData);

        if (bytes.length != UUID_BYTE_LENGTH) {

            throw new IllegalStateException("Decrypted UUID payload must be 16 bytes; got " + bytes.length);
        }
        final ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }
}
