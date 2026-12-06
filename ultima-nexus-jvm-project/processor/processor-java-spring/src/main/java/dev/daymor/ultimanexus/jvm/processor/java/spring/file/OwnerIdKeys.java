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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Turns an owner's id into the key of a background job, and back.
 *
 * <p>
 * A job's key is text, so an upload writes the owner's id as its {@code toString()}, and the job handler
 * parses it back into the owner's id type before it reads anything. Only the id types whose text form
 * round-trips unambiguously are supported: {@code UUID}, {@code Long}, {@code Integer} and {@code String}.
 * The processor refuses a background derivation on an entity with any other id type rather than generate a
 * handler that could not read its own key.
 * </p>
 *
 * {@snippet :
 *
 * if (OwnerIdKeys.isSupported(ownerIdType)) {
 *
 *     CodeBlock ownerId = OwnerIdKeys.parse(ownerIdType, CodeBlock.of("job.key()"));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class OwnerIdKeys {

    /** The owner id types whose text form a job key can carry. */
    private static final List<TypeName> SUPPORTED = List.of(ClassName.get(UUID.class), ClassName.get(Long.class),
        ClassName.get(Integer.class), ClassName.get(String.class));

    private OwnerIdKeys() {

        // Not instantiable
    }

    /**
     * Whether an owner id of that type can be carried as a job key.
     *
     * @param  ownerIdType the owning entity's boxed id type.
     * @return             {@code true} for {@code UUID}, {@code Long}, {@code Integer} and {@code String}.
     */
    public static boolean isSupported(final TypeName ownerIdType) {

        return SUPPORTED.contains(ownerIdType.box());
    }

    /**
     * The expression reading an owner id back from its key.
     *
     * @param  ownerIdType the owning entity's boxed id type; one {@link #isSupported(TypeName)} accepts.
     * @param  key         the expression yielding the key text.
     * @return             the expression yielding the owner id.
     */
    public static CodeBlock parse(final TypeName ownerIdType, final CodeBlock key) {

        final TypeName boxed = ownerIdType.box();

        if (ClassName.get(UUID.class).equals(boxed)) {

            return CodeBlock.of("$T.fromString($L)", UUID.class, key);
        }

        if (ClassName.get(String.class).equals(boxed)) {

            return key;
        }

        return CodeBlock.of("$T.valueOf($L)", boxed, key);
    }
}
