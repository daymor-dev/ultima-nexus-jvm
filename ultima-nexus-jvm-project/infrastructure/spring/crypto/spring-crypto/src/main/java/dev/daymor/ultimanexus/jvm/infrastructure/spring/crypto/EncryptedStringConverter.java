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

import java.nio.charset.StandardCharsets;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import org.jspecify.annotations.Nullable;

/**
 * JPA {@link AttributeConverter} that transparently encrypts
 * {@link String} entity attributes at rest using AES-GCM.
 *
 * <p>
 * Wire via standard JPA {@code @Convert} on the record component.
 * The annotation processor preserves the annotation on the
 * generated entity field (task 1.18 passthrough contract).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Customer(@Nullable UUID id, @Convert(converter = EncryptedStringConverter.class) String ssn) {}
 * }
 *
 * <p>
 * Not marked {@code autoApply = true} on purpose — opting in
 * explicitly per-field mirrors JPA spec guidance and avoids
 * accidentally encrypting every string column.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<@Nullable String, @Nullable String> {

    @Override
    public @Nullable String convertToDatabaseColumn(final @Nullable String attribute) {

        if (attribute == null) {

            return null;
        }
        return CryptoKeyHolder.require().encrypt(attribute.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public @Nullable String convertToEntityAttribute(final @Nullable String dbData) {

        if (dbData == null) {

            return null;
        }
        return new String(CryptoKeyHolder.require().decrypt(dbData), StandardCharsets.UTF_8);
    }
}
