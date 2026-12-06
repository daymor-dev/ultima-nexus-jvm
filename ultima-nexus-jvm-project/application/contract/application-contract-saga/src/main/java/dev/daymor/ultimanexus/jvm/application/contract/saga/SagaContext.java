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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The immutable state a saga threads from one step to the next.
 *
 * <p>
 * Steps in a saga are not independent: reserving stock produces a
 * reservation id the release compensation needs, and capturing a payment
 * produces a receipt the shipping step quotes. The context is where a
 * step publishes what the later ones — and its own compensation — will
 * need.
 * </p>
 *
 * <p>
 * It is immutable because a compensation must see exactly the values its
 * action recorded. A step that mutated shared state could have its
 * reservation id overwritten by a later step before the compensation ran,
 * releasing the wrong reservation. {@link #with(String, Object)} returns
 * a new context instead, so each step's view is fixed once taken.
 * Insertion order is preserved so a rendered saga reads in the order it
 * executed.
 * </p>
 *
 * {@snippet :
 *
 * SagaContext context = SagaContext.of("orderId", orderId);
 *
 * SagaContext afterReserve = context.with("reservationId", reservationId);
 *
 * String id = afterReserve.require("reservationId", String.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStep
 * @since  0.9.0
 */
public final class SagaContext {

    /** An empty context, the starting point of a saga with no input. */
    private static final SagaContext NO_VALUES = new SagaContext(Map.of());

    /** The published values, in publication order. */
    private final Map<String, Object> values;

    /**
     * Creates a context over the given values.
     *
     * @param values the values to carry, never {@code null}.
     */
    private SagaContext(final Map<String, Object> values) {

        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /**
     * Returns the empty context.
     *
     * @return a context carrying no values, never {@code null}.
     */
    public static SagaContext empty() {

        return NO_VALUES;
    }

    /**
     * Creates a context carrying a single value.
     *
     * @param  key   the name to publish under, never {@code null}.
     * @param  value the value to publish, never {@code null}.
     * @return       a context carrying the value, never {@code null}.
     */
    public static SagaContext of(final String key, final Object value) {

        return NO_VALUES.with(key, value);
    }

    /**
     * Creates a context carrying the given values.
     *
     * @param  values the values to carry, never {@code null}.
     * @return        a context carrying them, never {@code null}.
     */
    public static SagaContext ofAll(final Map<String, Object> values) {

        Objects.requireNonNull(values, "values");

        if (values.isEmpty()) {

            return NO_VALUES;
        }
        return new SagaContext(values);
    }

    /**
     * Returns a context carrying this one's values plus the given entry.
     *
     * <p>
     * Publishing under an existing key replaces that value in the
     * returned context; this context is unchanged.
     * </p>
     *
     * @param  key   the name to publish under, never {@code null}.
     * @param  value the value to publish, never {@code null}.
     * @return       a new context, never {@code null}.
     */
    public SagaContext with(final String key, final Object value) {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");

        final Map<String, Object> merged = new LinkedHashMap<>(values);
        merged.put(key, value);
        return new SagaContext(merged);
    }

    /**
     * Returns a context carrying this one's values plus the given ones.
     *
     * @param  other the values to add, never {@code null}.
     * @return       a new context, never {@code null}.
     */
    public SagaContext withAll(final Map<String, Object> other) {

        Objects.requireNonNull(other, "other");

        if (other.isEmpty()) {

            return this;
        }
        final Map<String, Object> merged = new LinkedHashMap<>(values);
        merged.putAll(other);
        return new SagaContext(merged);
    }

    /**
     * Returns the value published under the key, if any.
     *
     * @param  key  the name to look up, never {@code null}.
     * @param  type the type to read the value as, never {@code null}.
     * @param  <T>  the value type.
     * @return      the value, or empty when unpublished.
     */
    public <T> Optional<T> get(final String key, final Class<T> type) {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(type, "type");

        final @Nullable Object value = values.get(key);

        if (value == null) {

            return Optional.empty();
        }
        return Optional.of(type.cast(value));
    }

    /**
     * Returns the value published under the key, failing when absent.
     *
     * @param  key                      the name to look up, never
     *                                  {@code null}.
     * @param  type                     the type to read the value as,
     *                                  never {@code null}.
     * @param  <T>                      the value type.
     * @return                          the value, never {@code null}.
     * @throws IllegalArgumentException when nothing is published under
     *                                  the key.
     */
    public <T> T require(final String key, final Class<T> type) {

        return get(key, type).orElseThrow(() -> new IllegalArgumentException("No value published under '"
            + key
            + "' by any preceding saga step; published keys are "
            + values.keySet()));
    }

    /**
     * Returns every published value, in publication order.
     *
     * @return the values, never {@code null}.
     */
    public Map<String, Object> asMap() {

        return values;
    }

    @Override
    public boolean equals(final @Nullable Object obj) {

        return obj instanceof final SagaContext other && values.equals(other.values);
    }

    @Override
    public int hashCode() {

        return values.hashCode();
    }

    @Override
    public String toString() {

        return "SagaContext" + values.keySet();
    }
}
