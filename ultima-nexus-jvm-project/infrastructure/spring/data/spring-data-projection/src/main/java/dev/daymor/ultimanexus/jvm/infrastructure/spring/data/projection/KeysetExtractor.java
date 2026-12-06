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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection;

import java.lang.reflect.RecordComponent;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Reads the keyset value for one sort property from a single
 * row, abstracting away whether the row is a typed projection
 * record or a generic {@link Map} produced by the on-the-fly
 * {@code ?fields=} resolver.
 *
 * <p>
 * Cursor pagination needs the value of every sort-order property
 * for each returned row so it can build the opaque cursor token
 * the next request will carry. The two row shapes the framework
 * supports — typed {@code Projection<E>} records (named
 * projections) and {@link java.util.LinkedHashMap}-shaped tuple
 * rows (on-the-fly {@code ?fields=}) — read property values in
 * incompatible ways: the record exposes a {@link RecordComponent}
 * for each component, accessed via reflection on the canonical
 * accessor; the map exposes the value via {@link Map#get(Object)}.
 * Rather than scatter that branch through the cursor builder,
 * each entry point passes the appropriate extractor in.
 * </p>
 *
 * <p>
 * Only the top dotted segment of the property path is used to
 * find the value on the row — keyset properties are necessarily
 * top-level (you cannot order a query by a nested field that
 * isn't projected as its own column). The extractor must accept
 * the full property path the {@code Sort.Order} carries (e.g.
 * {@code "company.name"} when the leaf is a relationship-traversal
 * leaf) and resolve it against the row's known column / component
 * names.
 * </p>
 *
 * {@snippet :
 *
 * KeysetExtractor<CompanySummary> recordExtractor = KeysetExtractor.forRecord();
 *
 * Object value = recordExtractor.read(summaryRow, "name");
 *
 * KeysetExtractor<Map<String, Object>> mapExtractor = KeysetExtractor.forMap();
 *
 * Object dottedValue = mapExtractor.read(tupleRow, "company.name");
 * }
 *
 * @param  <R> The row type the extractor reads from.
 * @author     Malcolm Rozé
 * @see        ProjectionCriteriaSupport
 * @since      0.9.0
 */
@FunctionalInterface
public interface KeysetExtractor<R> {

    /** Path-segment separator shared with the dotted spelling. */
    char DOT = '.';

    /**
     * Reads the value of {@code propertyPath} on the given
     * {@code row}, returning {@code null} when the row carries
     * no value for that property.
     *
     * @param  row          the row to read from.
     * @param  propertyPath the dotted property path from the
     *                      {@code Sort.Order} — typically a
     *                      single segment but may be dotted when
     *                      a relationship-traversal leaf is the
     *                      ordering key.
     * @return              the value, or {@code null} when the
     *                      row carries no value for that
     *                      property.
     */
    @Nullable
    Object read(R row, String propertyPath);

    /**
     * Returns the extractor that reads from a typed projection
     * record by walking its {@link RecordComponent}s and
     * invoking the canonical accessor on the one whose name
     * matches the path's first segment.
     *
     * <p>
     * A property path's leading segment must match a record
     * component name; if no component matches, the extractor
     * returns {@code null}. Reflection failures are wrapped in
     * an {@link IllegalStateException} carrying the offending
     * component name and row.
     * </p>
     *
     * @return the record-row extractor.
     */
    static KeysetExtractor<Object> forRecord() {

        return RecordKeysetExtractor.INSTANCE;
    }

    /**
     * Returns the extractor that reads from a
     * {@link Map}-shaped tuple row produced by the on-the-fly
     * {@code ?fields=} resolver.
     *
     * <p>
     * The full {@code propertyPath} is looked up directly via
     * {@link Map#get(Object)} — the on-the-fly resolver keys
     * its result map by the same dotted form the
     * {@code Sort.Order} carries (the field name from
     * {@code ?fields=}), so no segment splitting is needed.
     * </p>
     *
     * @return the map-row extractor.
     */
    static KeysetExtractor<Map<String, Object>> forMap() {

        return MapKeysetExtractor.INSTANCE;
    }

    /**
     * Returns the leading segment of {@code propertyPath} — the
     * substring before the first {@value DOT}, or the whole path
     * when no dot is present. Shared by extractor implementations.
     *
     * @param  propertyPath the dotted property path.
     * @return              the leading segment.
     */
    static String topComponent(final String propertyPath) {

        final int dot = propertyPath.indexOf(DOT);

        if (dot < 0) {

            return propertyPath;
        }
        return propertyPath.substring(0, dot);
    }
}
