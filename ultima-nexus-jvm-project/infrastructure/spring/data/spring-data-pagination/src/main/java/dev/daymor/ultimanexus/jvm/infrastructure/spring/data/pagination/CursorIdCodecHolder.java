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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

/**
 * Process-wide registry of {@link CursorIdCodec}s keyed by entity class,
 * letting cursor pagination flatten an {@code @EmbeddedId} keyset value
 * into its inner scalar columns on the way out (encoding) and re-inflate
 * it on the way back in (decoding).
 *
 * <p>
 * The framework emits a static-initializer registration into each
 * generated entity whose identifier is an {@code @EmbeddedId} (a
 * strongly-typed id or a multi-component {@code @CompositeKey}). The
 * static {@link #flatten(Class, Map)} / {@link #inflate(Class, Map)}
 * methods are no-ops for an entity with no registered codec (a plain
 * scalar id), so the common case is untouched.
 * </p>
 *
 * <p>
 * The id keyset key is conventionally {@code "id"} (the JPA identifier
 * attribute Spring Data appends as the keyset tiebreaker). On flatten it
 * is replaced by the codec's dot-path component entries; on inflate those
 * entries are collapsed back into the single {@code "id"} embeddable.
 * </p>
 *
 * {@snippet :
 *
 * CursorIdCodecHolder.register(CompanyEntity.class, codec);
 *
 * Map<String, Object> wireKeyset = CursorIdCodecHolder.flatten(CompanyEntity.class, keyset);
 * Map<String, Object> springKeyset = CursorIdCodecHolder.inflate(CompanyEntity.class, wireKeyset);
 * }
 *
 * @author Malcolm Rozé
 * @see    CursorIdCodec
 * @since  0.9.0
 */
public final class CursorIdCodecHolder {

    /** The conventional JPA identifier attribute name Spring Data appends as the keyset tiebreaker. */
    private static final String ID_KEY = "id";

    /** Registry of embedded-id codecs keyed by entity class. */
    private static final Map<Class<?>, CursorIdCodec> CODECS = new ConcurrentHashMap<>();

    private CursorIdCodecHolder() {

        // Not instantiable
    }

    /**
     * Registers the embedded-id codec for the given entity class.
     * Idempotent — re-registering the same class replaces the codec.
     *
     * @param entityClass the entity class whose id is an {@code @EmbeddedId}
     * @param codec       the flatten / inflate codec
     */
    public static void register(final Class<?> entityClass, final CursorIdCodec codec) {

        CODECS.put(entityClass, codec);
    }

    /**
     * Flattens an embedded-id keyset value into its inner scalar
     * component entries for cursor-token encoding. Returns the keyset
     * unchanged when the entity has no registered codec or the keyset
     * carries no {@code "id"} entry.
     *
     * @param  entityClass the entity class
     * @param  keyset      the keyset whose {@code "id"} value may be an
     *                     embeddable
     * @return             a keyset whose id is expressed as flat scalar
     *                     component entries
     */
    public static Map<String, Object> flatten(final @Nullable Class<?> entityClass, final Map<String, Object> keyset) {

        final CursorIdCodec codec = codecFor(entityClass);

        if (codec == null || !codec.embeddableType().isInstance(keyset.get(ID_KEY))) {

            return keyset;
        }
        final Map<String, Object> flattened = new LinkedHashMap<>(keyset.size() + codec.componentPaths().size());

        for (final Map.Entry<String, Object> entry: keyset.entrySet()) {

            if (ID_KEY.equals(entry.getKey())) {

                flattened.putAll(codec.flatten().apply(entry.getValue()));
            } else {

                flattened.put(entry.getKey(), entry.getValue());
            }
        }
        return flattened;
    }

    /**
     * Inflates flat scalar component entries back into a single
     * embeddable {@code "id"} keyset value for Spring Data. Returns the
     * keyset unchanged when the entity has no registered codec or the
     * keyset carries none of the codec's component paths.
     *
     * @param  entityClass the entity class
     * @param  keyset      the keyset whose id may be expressed as flat
     *                     scalar component entries
     * @return             a keyset whose id is the embeddable Spring Data
     *                     expects
     */
    public static Map<String, Object> inflate(final @Nullable Class<?> entityClass, final Map<String, Object> keyset) {

        final CursorIdCodec codec = codecFor(entityClass);

        if (codec == null || !keyset.containsKey(codec.componentPaths().get(0))) {

            return keyset;
        }
        final Map<String, Object> components = new LinkedHashMap<>(codec.componentPaths().size());
        final Map<String, Object> inflated = new LinkedHashMap<>(keyset.size());
        boolean idInserted = false;

        for (final Map.Entry<String, Object> entry: keyset.entrySet()) {

            if (codec.componentPaths().contains(entry.getKey())) {

                components.put(entry.getKey(), entry.getValue());

                if (!idInserted) {

                    inflated.put(ID_KEY, null);
                    idInserted = true;
                }
            } else {

                inflated.put(entry.getKey(), entry.getValue());
            }
        }
        inflated.put(ID_KEY, codec.inflate().apply(components));
        return inflated;
    }

    private static @Nullable CursorIdCodec codecFor(final @Nullable Class<?> entityClass) {

        if (entityClass == null) {

            return null;
        }
        return CODECS.get(entityClass);
    }
}
