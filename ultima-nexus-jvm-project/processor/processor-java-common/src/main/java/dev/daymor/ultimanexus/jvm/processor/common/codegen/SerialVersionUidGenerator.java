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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Computes a deterministic {@code serialVersionUID} from the
 * structural signature of a generated entity class.
 *
 * <p>
 * The UID is derived from the fully qualified class name, the id
 * type, and the ordered list of properties (name and type). Two
 * entities with the same structure always produce the same UID;
 * adding, removing, or reordering a field changes it.
 * </p>
 *
 * {@snippet :
 *
 * long uid = SerialVersionUidGenerator.compute("com.example.CompanyEntity", TypeName.get(UUID.class),
 *     List.of(new PropertyDescriptor("name", TypeName.get(String.class), List.of(), false)));
 * // uid is a stable, non-zero long
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SerialVersionUidGenerator {

    /**
     * Mask to extract a single byte from a long value.
     */
    private static final long BYTE_MASK = 0xFFL;

    private SerialVersionUidGenerator() {}

    /**
     * Computes a deterministic serial version UID for the given
     * entity structure.
     *
     * <p>
     * The computation hashes the fully qualified class name, the id
     * type, and each property's name and type (in declaration order)
     * using SHA-256, then extracts a {@code long} from the first
     * eight bytes.
     * </p>
     *
     * {@snippet :
     *
     * TypeName stringType = TypeName.get(String.class);
     *
     * TypeName uuidType = TypeName.get(UUID.class);
     *
     * long uid = SerialVersionUidGenerator.compute("com.example.CompanyEntity", uuidType,
     *     List.of(new PropertyDescriptor("name", stringType, List.of(), false)));
     * }
     *
     * @param  qualifiedClassName the fully qualified entity class
     *                            name
     * @param  idType             the identifier type
     * @param  properties         the ordered property descriptors
     * @return                    a deterministic serial version UID
     */
    public static long compute(
        final String qualifiedClassName, final TypeName idType, final List<PropertyDescriptor> properties) {

        final MessageDigest digest;

        try {

            digest = MessageDigest.getInstance("SHA-256");
        } catch (final NoSuchAlgorithmException e) {

            throw new IllegalStateException("SHA-256 not available", e);
        }

        digest.update(qualifiedClassName.getBytes(StandardCharsets.UTF_8));
        digest.update(idType.toString().getBytes(StandardCharsets.UTF_8));

        for (final PropertyDescriptor property: properties) {

            digest.update(property.fieldName().getBytes(StandardCharsets.UTF_8));
            digest.update(property.type().toString().getBytes(StandardCharsets.UTF_8));
        }

        final byte[] hash = digest.digest();
        long uid = 0;

        for (int i = 0; i < Long.BYTES; i++) {

            uid = (uid << Byte.SIZE) | (hash[i] & BYTE_MASK);
        }
        return uid;
    }
}
