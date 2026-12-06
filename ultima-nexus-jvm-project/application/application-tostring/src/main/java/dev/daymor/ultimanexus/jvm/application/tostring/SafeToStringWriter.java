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

package dev.daymor.ultimanexus.jvm.application.tostring;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;

/**
 * Fluent builder that renders an object as
 * {@code ClassName(field=value, ...)} — the visual shape Java's
 * canonical record {@code toString} produces — while keeping
 * sensitive data out of logs.
 *
 * <p>
 * The writer is the runtime counterpart of the framework's
 * generated {@code toString} methods on entities and DTOs. It
 * honours {@link dev.daymor.ultimanexus.jvm.annotation.Masked}
 * through {@link MaskApplier}, summarises collections by size,
 * and renders relationship references by id so bidirectional
 * graphs never recurse. It is also safe to use directly from
 * hand-written code for the same guarantees.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public String toString() {
 *
 *     return SafeToStringWriter.of("Employee")
 *         .field("id", id)
 *         .field("name", name)
 *         .maskedField("password", password, MaskStrategy.FULL)
 *         .collectionField("roles", roles)
 *         .relationshipField("company", company, Company::getId)
 *         .build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MaskApplier
 * @see    dev.daymor.ultimanexus.jvm.annotation.Masked
 * @since  0.9.0
 */
// PMD: the writer's purpose IS to accumulate into a single buffer across the fluent
// chain (AvoidStringBufferField); per-field appends are intentional and parallel the
// codegen builders in processor-java-common — combining them would force opaque
// concatenations that hurt readability.
@SuppressWarnings({
    "PMD.AvoidStringBufferField", "PMD.ConsecutiveLiteralAppends"
})
public final class SafeToStringWriter {

    /** Marker rendered when a value is {@code null}. */
    static final String NULL_LITERAL = "null";

    /** Field separator inside the parentheses. */
    private static final String FIELD_SEPARATOR = ", ";

    /** Prefix opening the collection / map summary. */
    private static final String SIZE_PREFIX = "[size=";

    /** Buffer initial capacity sized for typical entity payloads. */
    private static final int INITIAL_CAPACITY = 96;

    /** The accumulating buffer. */
    private final StringBuilder buffer;

    /** Whether at least one field has been appended. */
    private boolean hasFields;

    private SafeToStringWriter(final String className) {

        Objects.requireNonNull(className, "className");
        this.buffer = new StringBuilder(INITIAL_CAPACITY).append(className).append('(');
    }

    /**
     * Starts a new writer for {@code className}.
     *
     * @param  className the simple name of the type being rendered;
     *                   never {@code null}
     * @return           a fresh writer positioned just inside the
     *                   opening parenthesis
     */
    public static SafeToStringWriter of(final String className) {

        return new SafeToStringWriter(className);
    }

    /**
     * Appends an ordinary field. {@code null} renders as
     * {@code "field=null"}; otherwise {@link Object#toString()}
     * is used.
     *
     * @param  name  the field name
     * @param  value the field value, may be {@code null}
     * @return       this writer for chaining
     */
    public SafeToStringWriter field(final String name, final @Nullable Object value) {

        appendNameEquals(name);
        appendNullable(value);
        return this;
    }

    /**
     * Appends a field whose value is masked through {@code function}
     * before rendering. A {@code null} value is rendered as
     * {@code "field=null"} (no masking call), matching the
     * short-circuit contract of {@link MaskApplier#apply}.
     *
     * @param  name     the field name
     * @param  value    the source value, may be {@code null}
     * @param  function the masking function; typically a
     *                  {@link dev.daymor.ultimanexus.jvm.annotation.MaskStrategy}
     *                  constant
     * @return          this writer for chaining
     */
    public
        SafeToStringWriter maskedField(final String name, final @Nullable String value, final MaskFunction function) {

        Objects.requireNonNull(function, "function");
        appendNameEquals(name);
        appendNullable(MaskApplier.apply(value, function));
        return this;
    }

    /**
     * Appends a collection field as {@code "field=[size=N]"}; the
     * contents are never inspected. A {@code null} collection
     * renders as {@code "field=null"}.
     *
     * @param  name  the field name
     * @param  value the collection, may be {@code null}
     * @return       this writer for chaining
     */
    public SafeToStringWriter collectionField(final String name, final @Nullable Collection<?> value) {

        appendNameEquals(name);

        if (value == null) {

            buffer.append(NULL_LITERAL);
        } else {

            appendSizeSummary(value.size());
        }
        return this;
    }

    /**
     * Appends a map field as {@code "field=[size=N]"}; the entries
     * are never inspected. A {@code null} map renders as
     * {@code "field=null"}.
     *
     * @param  name  the field name
     * @param  value the map, may be {@code null}
     * @return       this writer for chaining
     */
    public SafeToStringWriter mapField(final String name, final @Nullable Map<?, ?> value) {

        appendNameEquals(name);

        if (value == null) {

            buffer.append(NULL_LITERAL);
        } else {

            appendSizeSummary(value.size());
        }
        return this;
    }

    /**
     * Appends a relationship field as
     * {@code "field=ClassName(id=<id>)"} using {@code idExtractor}
     * to read only the related entity's id. A {@code null}
     * relationship renders as {@code "field=null"}. Rendering the
     * id alone breaks bidirectional cycles without coupling the
     * writer to JPA or to a specific identity contract.
     *
     * @param  <R>         the related entity type
     * @param  name        the field name
     * @param  value       the related entity, may be {@code null}
     * @param  idExtractor reads the id from {@code value}; never
     *                     {@code null}
     * @return             this writer for chaining
     */
    public <R> SafeToStringWriter relationshipField(
        final String name, final @Nullable R value, final Function<? super R, ?> idExtractor) {

        Objects.requireNonNull(idExtractor, "idExtractor");
        appendNameEquals(name);

        if (value == null) {

            buffer.append(NULL_LITERAL);
        } else {

            buffer.append(value.getClass().getSimpleName()).append("(id=");
            appendNullable(idExtractor.apply(value));
            buffer.append(')');
        }
        return this;
    }

    /**
     * Closes the open parenthesis and returns the rendered string.
     * The writer must not be reused after this call.
     *
     * @return the assembled {@code toString}
     */
    public String build() {

        buffer.append(')');
        return buffer.toString();
    }

    private void appendNameEquals(final String name) {

        if (hasFields) {

            buffer.append(FIELD_SEPARATOR);
        } else {

            hasFields = true;
        }
        buffer.append(name).append('=');
    }

    private void appendNullable(final @Nullable Object value) {

        if (value == null) {

            buffer.append(NULL_LITERAL);
        } else {

            buffer.append(value);
        }
    }

    private void appendSizeSummary(final int size) {

        buffer.append(SIZE_PREFIX).append(size).append(']');
    }
}
