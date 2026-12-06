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

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Converts an entity's {@code @EmbeddedId} keyset value between its
 * opaque embeddable form (the shape Spring Data keyset scrolling reads
 * from and compares against the database) and a flat map of its inner
 * scalar columns (the shape the cursor wire token encodes).
 *
 * <p>
 * Spring Data keyset scrolling appends the entity identifier as the
 * stable tiebreaker. For an {@code @EmbeddedId} that identifier is the
 * embeddable object, which the cursor token codec cannot encode (it only
 * supports scalar leaf types). This codec lets the framework flatten the
 * embeddable into its inner scalar component(s) — keyed by the dot-path
 * {@code <idField>.<component>} — before encoding, and re-inflate them
 * back into the embeddable before handing the keyset to Spring Data. The
 * keyset SQL comparison is unchanged (Hibernate decomposes the embeddable
 * into its columns itself); only the wire representation is flattened.
 * </p>
 *
 * {@snippet :
 *
 * // Registered by the generated entity (strongly-typed single component):
 * CursorIdCodec codec = CursorIdCodec.of(CompanyIdEmbeddable.class, List.of("id.value"),
 *     id -> Map.of("id.value", ((CompanyIdEmbeddable) id).value()),
 *     scalars -> new CompanyIdEmbeddable((UUID) scalars.get("id.value")));
 * }
 *
 * @param  embeddableType the embeddable id type; the flatten path only
 *                        applies to a keyset value of this type, so a
 *                        projection whose id is already flat passes
 *                        through untouched
 * @param  componentPaths the ordered dot-path keys of the inner scalar
 *                        components (e.g. {@code ["id.value"]} or
 *                        {@code ["id.tenantId", "id.companyId"]})
 * @param  flatten        unwraps an embeddable id into a map keyed by
 *                        {@link #componentPaths()} with scalar values
 * @param  inflate        rebuilds the embeddable id from a map keyed by
 *                        {@link #componentPaths()}
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record CursorIdCodec(
    Class<?> embeddableType, List<String> componentPaths, Function<Object, Map<String, Object>> flatten,
    Function<Map<String, Object>, Object> inflate) {

    /**
     * Defensively copies the component-path list.
     *
     * @param embeddableType the embeddable id type
     * @param componentPaths the ordered dot-path keys
     * @param flatten        the embeddable-to-scalars function
     * @param inflate        the scalars-to-embeddable function
     */
    public CursorIdCodec {

        componentPaths = List.copyOf(componentPaths);
    }

    /**
     * Convenience factory mirroring the canonical constructor.
     *
     * @param  embeddableType the embeddable id type
     * @param  componentPaths the ordered dot-path keys
     * @param  flatten        the embeddable-to-scalars function
     * @param  inflate        the scalars-to-embeddable function
     * @return                the codec
     */
    public static CursorIdCodec of(
        final Class<?> embeddableType, final List<String> componentPaths,
        final Function<Object, Map<String, Object>> flatten, final Function<Map<String, Object>, Object> inflate) {

        return new CursorIdCodec(embeddableType, componentPaths, flatten, inflate);
    }
}
