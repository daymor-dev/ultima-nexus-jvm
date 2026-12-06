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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * The part of storing an ordered list of children that does not depend on the child: working out which rows are new,
 * which are kept and which are gone, and refusing a list that names a child the parent does not have.
 *
 * <p>
 * The generated accessor of a parent's collection hands this the children as stored and the rows as submitted, and
 * says how to create, update and remove one child. A row naming an identifier that is not among the stored children -
 * another parent's child, or one removed meanwhile - is refused as invalid input before anything is written, so a
 * crafted request cannot touch a child the parent does not have.
 * </p>
 *
 * {@snippet :
 *
 * FrontendChildren.sync("books", stored, book -> book.getId().toString(), rows, writer);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendChildren {

    /** The start of the message refusing an input left empty. */
    private static final String REQUIRED_VALUE = "A value is required for ";

    private FrontendChildren() {

        // Not instantiable
    }

    /**
     * Stores the submitted rows over the stored children.
     *
     * @param <M>        the child's type.
     * @param collection the collection's name, which names the row in a refusal.
     * @param stored     the parent's children as stored.
     * @param idOf       reads a stored child's identifier as text.
     * @param submitted  the rows, in the order they are to be in.
     * @param writer     writes one child.
     */
    public static <M> void sync(
        final String collection, final List<M> stored, final Function<M, String> idOf, final List<UiChildRow> submitted,
        final FrontendChildWriter<M> writer) {

        final List<UiChildRow> rows = submitted.stream().filter(row -> !row.isBlank()).toList();
        final Map<String, M> byId = new LinkedHashMap<>();

        for (final M child: stored) {

            byId.put(idOf.apply(child), child);
        }
        final Set<String> kept = keptIds(collection, byId.keySet(), rows);

        byId.forEach((id, child) -> {

            if (!kept.contains(id)) {

                writer.delete(child);
            }
        });
        IntStream.range(0, rows.size()).forEach(index -> {

            final UiChildRow row = rows.get(index);
            final String id = row.id();

            if (id == null) {

                writer.create(row, index);
            } else {

                writer.update(byId.get(id), row, index);
            }
        });
    }

    // Every identifier must be one the parent has, once: checked before anything is written.
    private static Set<String> keptIds(final String collection, final Set<String> known, final List<UiChildRow> rows) {

        final Set<String> kept = new HashSet<>();

        for (final UiChildRow row: rows) {

            final String id = row.id();

            if (id != null && (!known.contains(id) || !kept.add(id))) {

                throw new InvalidInputException(
                    "The " + collection + " list names a row the parent does not have: " + id);
            }
        }
        return kept;
    }

    /**
     * Turns the text of an input into the property's value.
     *
     * <p>
     * An empty input is no value. Text that does not parse is refused as invalid input naming the field, instead of
     * failing as a storage error.
     * </p>
     *
     * @param  <T>    the property's type.
     * @param  field  the property name.
     * @param  raw    the input's text.
     * @param  parser turns non-empty text into the value.
     * @return        the value, or {@code null} for an empty input.
     */
    public static <
        T> @Nullable T value(final String field, final @Nullable String raw, final Function<String, T> parser) {

        if (raw == null || raw.isBlank()) {

            return null;
        }

        try {

            return parser.apply(raw.strip());
        } catch (final IllegalArgumentException ex) {

            throw new InvalidInputException("The value of " + field + " is not valid: " + raw, ex);
        }
    }

    /**
     * Returns the text of a string input, which is empty rather than absent when nothing was typed.
     *
     * @param  raw the input's text.
     * @return     the text, never {@code null}.
     */
    public static String text(final @Nullable String raw) {

        if (raw == null) {

            return "";
        }
        return raw;
    }

    /**
     * Returns the text of a string input the child cannot be stored without, refusing an empty one as invalid input
     * naming the field instead of letting the store refuse it.
     *
     * @param  field the property name.
     * @param  raw   the input's text.
     * @return       the text as typed.
     */
    public static String requiredText(final String field, final @Nullable String raw) {

        if (raw == null || raw.isBlank()) {

            throw new InvalidInputException(REQUIRED_VALUE + field + '.');
        }
        return raw;
    }

    /**
     * Returns the text an input shows for a stored value.
     *
     * @param  value the stored value.
     * @return       its text, empty for no value.
     */
    public static String show(final @Nullable Object value) {

        if (value == null) {

            return "";
        }
        return String.valueOf(value);
    }

    /**
     * Refuses an input left empty that the child cannot be stored without.
     *
     * @param  <T>   the property's type.
     * @param  field the property name.
     * @param  value what the input was turned into.
     * @return       the value.
     */
    public static <T> T required(final String field, final @Nullable T value) {

        if (value == null) {

            throw new InvalidInputException(REQUIRED_VALUE + field + '.');
        }
        return value;
    }
}
