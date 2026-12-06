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

package dev.daymor.ultimanexus.jvm.application.contract.history;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Converts a revision's recorded field values to and from the text a
 * store keeps them in.
 *
 * <p>
 * A history store persists the recorded state as a single document so the
 * trail stays neutral over entity shape, which means it needs a
 * serializer — but pinning one would drag a specific JSON library into
 * the persistence backend and make the framework's own choice of
 * serializer non-negotiable for consumers. This seam keeps that choice
 * pluggable: the framework supplies a binding over the serializer the
 * application already uses, and an application with a different one
 * supplies its own.
 * </p>
 *
 * <p>
 * A decoded state must preserve the encoded iteration order, so a
 * rendered revision lists an entity's fields the way the entity declares
 * them rather than in an arbitrary order that shifts between reads.
 * </p>
 *
 * {@snippet :
 * HistoryStateCodec codec = ...;
 *
 * String document = codec.encode(Map.of("reference", "ORD-1002"));
 *
 * Map<String, Object> state = codec.decode(document);
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecord
 * @since  0.9.0
 */
public interface HistoryStateCodec {

    /**
     * Encodes a revision's recorded field values to storable text.
     *
     * @param  state the recorded field values, never {@code null}.
     * @return       the encoded document, never {@code null}.
     */
    String encode(Map<String, @Nullable Object> state);

    /**
     * Decodes a stored document back to a revision's field values,
     * preserving the encoded order.
     *
     * @param  document the stored document, never {@code null}.
     * @return          the recorded field values, never {@code null}.
     */
    Map<String, @Nullable Object> decode(String document);
}
