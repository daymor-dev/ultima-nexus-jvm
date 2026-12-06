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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Plain-Java equality helper backing the RFC 6902 {@code test}
 * verb. Provides typed comparison primitives the generated
 * {@link PatchApplier} dispatches to when comparing a strongly-
 * typed Java value against a loosely-typed JSON-tree value
 * carried by an incoming patch operation.
 *
 * <p>
 * RFC 6902 §4.6 defines {@code test} success in terms of "JSON
 * value equality" — strings are equal as character sequences,
 * numbers are equal when their mathematical values are equal
 * (regardless of representation), arrays are equal when they
 * have the same length and every element is equal at the same
 * index, and objects are equal when they contain the same set
 * of member names and every member's value is equal. {@code null}
 * is equal only to {@code null}; values of different JSON types
 * are never equal.
 * </p>
 *
 * <p>
 * The generated walker dispatches as follows:
 * </p>
 * <ul>
 * <li>Scalar leaves (string-, boolean-, temporal-, UUID-shaped)
 * coerce the wire value through
 * {@link PatchValueCoercion} and compare via
 * {@link Objects#equals(Object, Object)}. The dispatcher methods
 * here ({@code stringEqual}, {@code booleanEqual}, …) wrap that
 * coercion in a try-catch so a wire value that fails to coerce
 * (e.g. an enum string with no matching constant, an unparseable
 * UUID literal, a non-numeric string for a numeric target)
 * returns {@code false} cleanly — RFC 6902 {@code test} reports
 * the precondition as "not satisfied" (412), it does NOT
 * report a 400.</li>
 * <li>Numeric leaves go through {@link #numericEqual} which
 * promotes both operands to {@link BigDecimal} and compares
 * with {@link BigDecimal#compareTo} — this is the only Java
 * idiom that satisfies RFC 6902 §4.6 numeric equivalence.
 * {@link BigDecimal#equals(Object)} is scale-sensitive
 * ({@code 1.0} vs {@code 1.00} compare unequal) and would
 * violate the spec.</li>
 * <li>Embeddable leaves dispatch to the per-embeddable
 * {@code testEqualOn{Embeddable}} helper emitted by the
 * processor, which uses {@link #mapKeySetEqualUnderStrict} to
 * reject extra wire keys (RFC 6902 §4.6 set-equality of object
 * members) and recurses into each declared field.</li>
 * <li>List leaves go through {@link #listEqual} with a per-
 * element comparator the generator picks at compile time.</li>
 * </ul>
 *
 * {@snippet :
 *
 * boolean ok = PatchTestEquality.numericEqual(BigDecimal.valueOf(1.0), 1); // true
 *
 * boolean ok = PatchTestEquality.stringEqual("ACTIVE", "active"); // false (case-sensitive)
 *
 * boolean ok = PatchTestEquality.listEqual(typedTags, wireValue, PatchTestEquality::stringEqual);
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplier
 * @see    PatchValueCoercion
 * @since  0.9.0
 */
public final class PatchTestEquality {

    private PatchTestEquality() {

        // Not instantiable
    }

    /**
     * Compares two numeric values per RFC 6902 §4.6 — equal when
     * their mathematical values are equal regardless of
     * representation. Both operands are promoted to
     * {@link BigDecimal} and compared with
     * {@link BigDecimal#compareTo} (NOT
     * {@link BigDecimal#equals}, which is scale-sensitive).
     *
     * <p>
     * {@code null} is equal only to {@code null}.
     * </p>
     *
     * @param  typed the strongly-typed numeric field value, or
     *               {@code null}.
     * @param  wire  the loosely-typed wire value (any
     *               {@link Number} subtype, or {@link CharSequence}
     *               parseable as a number), or {@code null}.
     * @return       {@code true} when the values are mathematically
     *               equal.
     */
    public static boolean numericEqual(final @Nullable Object typed, final @Nullable Object wire) {

        if (typed == null || wire == null) {

            return typed == null && wire == null;
        }
        final BigDecimal left = toBigDecimalOrNull(typed);
        final BigDecimal right = toBigDecimalOrNull(wire);

        if (left == null || right == null) {

            return false;
        }
        return left.compareTo(right) == 0;
    }

    /**
     * Compares two string values per RFC 6902 §4.6 — equal when
     * their character sequences are identical. Coerces the wire
     * value through {@link PatchValueCoercion#toStringValue} and
     * compares with {@link Objects#equals(Object, Object)}.
     *
     * @param  typed the strongly-typed string field value, or
     *               {@code null}.
     * @param  wire  the wire value, or {@code null}.
     * @return       {@code true} when the values are equal.
     */
    public static boolean stringEqual(final @Nullable Object typed, final @Nullable Object wire) {

        return Objects.equals(typed, PatchValueCoercion.toStringValue(wire));
    }

    /**
     * Compares two boolean values. Returns {@code false} cleanly
     * when the wire value is neither {@link Boolean} nor a
     * "true" / "false" string.
     *
     * @param  typed the strongly-typed boolean field value, or
     *               {@code null}.
     * @param  wire  the wire value, or {@code null}.
     * @return       {@code true} when the values are equal.
     */
    public static boolean booleanEqual(final @Nullable Object typed, final @Nullable Object wire) {

        return Objects.equals(typed, coerceQuietly(wire, PatchValueCoercion::toBooleanValue));
    }

    /**
     * Compares two UUID values. Returns {@code false} cleanly
     * when the wire value is not a parseable UUID literal.
     *
     * @param  typed the strongly-typed UUID field value, or
     *               {@code null}.
     * @param  wire  the wire value, or {@code null}.
     * @return       {@code true} when the values are equal.
     */
    public static boolean uuidEqual(final @Nullable Object typed, final @Nullable Object wire) {

        return Objects.equals(typed, coerceQuietly(wire, PatchValueCoercion::toUuid));
    }

    /**
     * Compares two enum values. Returns {@code false} cleanly
     * when the wire string does not name a declared constant of
     * {@code enumType}.
     *
     * @param  enumType the target enum class.
     * @param  typed    the strongly-typed enum field value, or
     *                  {@code null}.
     * @param  wire     the wire value, or {@code null}.
     * @param  <E>      the enum type.
     * @return          {@code true} when the values are equal.
     */
    public static <E extends Enum<E>> boolean enumEqual(
        final Class<E> enumType, final @Nullable Object typed, final @Nullable Object wire) {

        if (wire == null) {

            return typed == null;
        }

        try {

            return Objects.equals(typed, PatchValueCoercion.toEnum(enumType, wire));
        } catch (final InvalidPatchOperationException ex) {

            return false;
        }
    }

    /**
     * Compares two temporal-shaped values (UUID-like dispatch).
     * Pluggable on the coercion function so the generator can
     * reuse this for {@link java.time.Instant},
     * {@link java.time.LocalDate},
     * {@link java.time.LocalDateTime},
     * {@link java.time.OffsetDateTime}, and
     * {@link java.time.ZonedDateTime}.
     *
     * @param  typed   the strongly-typed temporal field value, or
     *                 {@code null}.
     * @param  wire    the wire value, or {@code null}.
     * @param  coercer the coercion function from
     *                 {@link PatchValueCoercion}.
     * @return         {@code true} when the values are equal.
     */
    public static
        boolean coercedEqual(final @Nullable Object typed, final @Nullable Object wire, final QuietCoercer coercer) {

        return Objects.equals(typed, coerceQuietly(wire, coercer));
    }

    /**
     * Compares two list values per RFC 6902 §4.6 — equal when
     * they have the same length and every element is equal at
     * the same index per {@code perElement}. Returns
     * {@code false} cleanly when the wire value is not a
     * {@link List}.
     *
     * @param  typedList  the strongly-typed list field value, or
     *                    {@code null}.
     * @param  wire       the wire value, or {@code null}.
     * @param  perElement the per-element comparator the generator
     *                    selects at compile time.
     * @return            {@code true} when the lists are equal.
     */
    public static boolean listEqual(
        final @Nullable List<?> typedList, final @Nullable Object wire, final ElementComparator perElement) {

        if (typedList == null || wire == null) {

            return typedList == null && wire == null;
        }

        if (!(wire instanceof final List<?> wireList) || typedList.size() != wireList.size()) {

            return false;
        }
        boolean equal = true;

        for (int i = 0; equal && i < typedList.size(); i++) {

            equal = perElement.equal(typedList.get(i), wireList.get(i));
        }
        return equal;
    }

    /**
     * Compares a strongly-typed {@link Set} against a wire JSON
     * array (deserialised as a {@link List} with arbitrary order)
     * for set-equality semantics — both collections must contain
     * the same elements without regard to order. Per RFC 6902 §4.6
     * the {@code test} verb succeeds when the values are equal,
     * and for unordered collections "equal" means "same multiset
     * of elements".
     *
     * <p>
     * The wire side may contain duplicates; when the typed
     * {@link Set} cannot, the comparison treats wire-side
     * duplicates as a non-match (sizes differ after dedup). The
     * comparator is applied symmetrically — for every typed
     * element there must be at least one matching wire element
     * not yet paired.
     * </p>
     *
     * @param  typedSet   the strongly-typed set, or {@code null}.
     * @param  wire       the wire value, or {@code null}.
     * @param  perElement the per-element comparator the generator
     *                    selects at compile time.
     * @return            {@code true} when the set and wire array
     *                    represent the same multiset of elements.
     */
    public static boolean multisetEqual(
        final @Nullable Set<?> typedSet, final @Nullable Object wire, final ElementComparator perElement) {

        if (typedSet == null || wire == null) {

            return typedSet == null && wire == null;
        }
        boolean equal = wire instanceof List<?> wireList0 && typedSet.size() == wireList0.size();

        if (equal) {

            equal = pairwiseMatch(typedSet, (List<?>) wire, perElement);
        }
        return equal;
    }

    private static
        boolean pairwiseMatch(final Set<?> typedSet, final List<?> wireList, final ElementComparator perElement) {

        final boolean[] paired = new boolean[wireList.size()];
        final Iterator<?> iterator = typedSet.iterator();
        boolean equal = true;

        while (equal && iterator.hasNext()) {

            equal = pairOne(iterator.next(), wireList, paired, perElement);
        }
        return equal;
    }

    private static boolean pairOne(
        final Object typed, final List<?> wireList, final boolean[] paired, final ElementComparator perElement) {

        boolean matched = false;

        for (int i = 0; !matched && i < wireList.size(); i++) {

            if (!paired[i] && perElement.equal(typed, wireList.get(i))) {

                paired[i] = true;
                matched = true;
            }
        }
        return matched;
    }

    /**
     * Strict-mode helper for the per-embeddable
     * {@code testEqualOn{Embeddable}} generated method — returns
     * {@code true} when the wire map contains exactly the known
     * field names and nothing else (RFC 6902 §4.6 set-equality
     * of object members under STRICT pointer-check).
     *
     * <p>
     * Under {@code PointerCheck.LENIENT} the generator skips this
     * call and accepts any superset.
     * </p>
     *
     * @param  wireMap         the wire object as a {@link Map}.
     * @param  knownFieldNames the declared field names of the
     *                         embeddable.
     * @return                 {@code true} when the key sets are
     *                         equal.
     */
    public static boolean mapKeySetEqualUnderStrict(final Map<?, ?> wireMap, final Set<String> knownFieldNames) {

        if (wireMap.size() != knownFieldNames.size()) {

            return false;
        }

        for (final Object key: wireMap.keySet()) {

            if (!(key instanceof final String name) || !knownFieldNames.contains(name)) {

                return false;
            }
        }
        return true;
    }

    /**
     * Compares a typed singular-relationship target against a
     * wire reference per the framework's RFC 6902 {@code test}
     * extension — the wire form is either {@code null} (asserts
     * the relationship is unassigned) or
     * {@code {"id": "&hellip;"}} (asserts the assigned target's
     * id is equal to the wire id, after string coercion).
     *
     * <p>
     * The relationship's id is read via {@code getId()} via
     * reflection-free {@link Object#toString()} comparison,
     * meeting RFC 6902 §4.6 for two scalar values. Anything
     * that isn't a {@link Map} with a single {@code id} member
     * (or {@code null}) yields {@code false}.
     * </p>
     *
     * @param  related the strongly-typed relationship target,
     *                 or {@code null}.
     * @param  wire    the wire value, or {@code null}.
     * @return         {@code true} when the relationship-id
     *                 references match.
     */
    public static boolean relationshipIdEqual(final @Nullable Object related, final @Nullable Object wire) {

        if (wire == null) {

            return related == null;
        }

        if (related == null
            || !(wire instanceof final Map<?, ?> wireMap)
            || wireMap.size() != 1
            || !wireMap.containsKey("id")) {

            return false;
        }
        final Object typedId = readIdReflectively(related);
        return typedId != null
            && Objects.equals(typedId.toString(), PatchValueCoercion.toStringValue(wireMap.get("id")));
    }

    @Nullable
    private static Object readIdReflectively(final Object entity) {

        try {

            return entity.getClass().getMethod("getId").invoke(entity);
        } catch (final ReflectiveOperationException ex) {

            return null;
        }
    }

    @Nullable
    private static Object coerceQuietly(final @Nullable Object wire, final QuietCoercer coercer) {

        try {

            return coercer.coerce(wire);
        } catch (final InvalidPatchOperationException ex) {

            return null;
        }
    }

    @Nullable
    private static BigDecimal toBigDecimalOrNull(final Object value) {

        try {

            return PatchValueCoercion.toBigDecimal(value);
        } catch (final InvalidPatchOperationException ex) {

            return null;
        }
    }

    /**
     * Per-element comparator function used by
     * {@link #listEqual(List, Object, ElementComparator)}. The
     * generator selects the appropriate comparator at compile
     * time — {@link #stringEqual} for {@code List<String>},
     * {@link #numericEqual} for {@code List<Long>}, the per-
     * embeddable {@code testEqualOn{Embeddable}} for
     * {@code List<Embeddable>}, and so on.
     */
    @FunctionalInterface
    public interface ElementComparator {

        /**
         * Compares one typed element against one wire element.
         *
         * @param  typed the strongly-typed list element.
         * @param  wire  the wire element.
         * @return       {@code true} when the elements are equal.
         */
        boolean equal(@Nullable Object typed, @Nullable Object wire);
    }

    /**
     * Quiet coercion function used by
     * {@link #coercedEqual(Object, Object, QuietCoercer)} and the
     * other {@code *Equal} helpers. Wraps a
     * {@link PatchValueCoercion} method reference so the test
     * helpers can swallow {@link InvalidPatchOperationException}
     * uniformly.
     */
    @FunctionalInterface
    public interface QuietCoercer {

        /**
         * Coerces a wire value.
         *
         * @param  wire                           the wire value.
         * @return                                the coerced value.
         * @throws InvalidPatchOperationException if the wire value
         *                                        cannot be coerced.
         */
        @Nullable
        Object coerce(@Nullable Object wire);
    }
}
