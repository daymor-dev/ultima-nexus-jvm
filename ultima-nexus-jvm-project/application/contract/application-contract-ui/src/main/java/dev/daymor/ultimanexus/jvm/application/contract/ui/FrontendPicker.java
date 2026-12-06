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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Turns the identifier a form submitted for a to-one relationship into the related row.
 *
 * <p>
 * A generated Vaadin or htmx form offers the related rows its viewer may read and submits the chosen one's
 * identifier. The row is looked up among those same rows, never among every row the store holds, so a crafted
 * identifier cannot attach a row the viewer was never offered.
 * </p>
 *
 * {@snippet :
 *
 * Team team = FrontendPicker.chosen(teamService.findAll(), values.get("team"), "team");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendPicker {

    /** The static method a domain type builds itself through. */
    private static final String BUILDER = "builder";

    /** The builder method naming the identifier. */
    private static final String ID = "id";

    /** The builder method producing the value. */
    private static final String BUILD = "build";

    private FrontendPicker() {

        // Not instantiable
    }

    /**
     * Returns the offered row the submitted identifier names.
     *
     * @param  <T>                   the row type.
     * @param  rows                  the rows the viewer may read.
     * @param  id                    the submitted identifier; blank when nothing was chosen.
     * @param  field                 the relationship's name, for the refusal.
     * @return                       the chosen row, or {@code null} when nothing was chosen.
     * @throws InvalidInputException when the identifier names no offered row.
     */
    public static <T> @Nullable T chosen(final List<T> rows, final @Nullable String id, final String field) {

        if (id == null || id.isBlank()) {

            return null;
        }

        for (final T row: rows) {

            if (id.equals(FrontendOptions.idOf(row))) {

                return row;
            }
        }
        throw FrontendPickerLookup.refused(id, field);
    }

    /**
     * Returns the chosen row, refusing a submission that chose none.
     *
     * {@snippet :
     *
     * Team team = FrontendPicker.required(FrontendPicker.chosen(teams, values.get("team"), "team"), "team");
     * }
     *
     * @param  <T>                   the row type.
     * @param  row                   the chosen row, or {@code null} when nothing was chosen.
     * @param  field                 the relationship's name, for the refusal.
     * @return                       the chosen row.
     * @throws InvalidInputException when nothing was chosen.
     */
    public static <T> T required(final @Nullable T row, final String field) {

        if (row == null) {

            throw new InvalidInputException("A row must be chosen for " + field + '.');
        }
        return row;
    }

    /**
     * Returns the related type's instance for the offered row the submitted identifier names, carrying that
     * identifier only.
     *
     * <p>
     * A typed client reads the related rows as response records but writes the relationship as the related type, of
     * which the request carries nothing beyond the identifier. The type is built through its {@code builder()}.
     * </p>
     *
     * {@snippet :
     *
     * Team team = FrontendPicker.referenceTo(Team.class, teamClient.findAll(...).content(), "42", "team");
     * }
     *
     * @param  <T>                   the related type.
     * @param  type                  the related type the request carries.
     * @param  rows                  the rows the viewer may read.
     * @param  id                    the submitted identifier; blank when nothing was chosen.
     * @param  field                 the relationship's name, for the refusal.
     * @return                       the reference, or {@code null} when nothing was chosen.
     * @throws InvalidInputException when the identifier names no offered row.
     */
    public static <T> @Nullable T referenceTo(
        final Class<T> type, final List<?> rows, final @Nullable String id, final String field) {

        final Object row = chosen(rows, id, field);

        if (row == null) {

            return null;
        }
        return instantiate(type, FrontendOptions.identifierOf(row));
    }

    /**
     * Returns the row the submitted identifier names, looked up by identifier rather than among a listed page.
     *
     * <p>
     * A picker that searches its rows offers only a page of them, so the row a submission names is fetched through the
     * related entity's own read, which applies the same ownership and read scope. A row that read does not answer is
     * one the viewer was never offered.
     * </p>
     *
     * {@snippet :
     *
     * Team team = FrontendPicker.found(values.get("team"), "team", UUID::fromString, teamService::findById);
     * }
     *
     * @param  <T>                   the row type.
     * @param  <I>                   the identifier type of the related entity.
     * @param  id                    the submitted identifier; blank when nothing was chosen.
     * @param  field                 the relationship's name, for the refusal.
     * @param  parse                 turns the submitted text into the identifier.
     * @param  lookup                reads the row of an identifier, failing when the caller may not read it.
     * @return                       the row, or {@code null} when nothing was chosen.
     * @throws InvalidInputException when the identifier names no row the viewer may read.
     */
    public static <T, I> @Nullable T found(
        final @Nullable String id, final String field, final Function<String, I> parse, final Function<I, T> lookup) {

        return FrontendPickerLookup.found(id, field, parse, lookup);
    }

    /**
     * Returns the related type's instance for the row the submitted identifier names, looked up by identifier and
     * carrying that identifier only.
     *
     * {@snippet :
     *
     * Team team = FrontendPicker.foundReference(Team.class, "42", "team", UUID::fromString, teamClient::findById);
     * }
     *
     * @param  <T>                   the related type.
     * @param  <I>                   the identifier type of the related entity.
     * @param  type                  the related type the request carries.
     * @param  id                    the submitted identifier; blank when nothing was chosen.
     * @param  field                 the relationship's name, for the refusal.
     * @param  parse                 turns the submitted text into the identifier.
     * @param  lookup                reads the row of an identifier, failing when the caller may not read it.
     * @return                       the reference, or {@code null} when nothing was chosen.
     * @throws InvalidInputException when the identifier names no row the viewer may read.
     */
    public static <T, I> @Nullable T foundReference(
        final Class<T> type, final @Nullable String id, final String field, final Function<String, I> parse,
        final Function<I, ?> lookup) {

        final Object row = FrontendPickerLookup.found(id, field, parse, lookup);

        if (row == null) {

            return null;
        }
        return instantiate(type, FrontendOptions.identifierOf(row));
    }

    /**
     * Returns the option of the row an identifier names, for a drop-down that must keep showing it.
     *
     * <p>
     * Nothing is returned, rather than a refusal, for an identifier the viewer may not read: the form that asks
     * keeps the row under its identifier instead.
     * </p>
     *
     * {@snippet :
     *
     * FrontendOption team = FrontendPicker.optionOf("42", "name", UUID::fromString, teamService::findById);
     * }
     *
     * @param  <I>           the identifier type of the related entity.
     * @param  id            the identifier.
     * @param  labelProperty the property naming a row, or an empty string for its identifier.
     * @param  parse         turns the text into the identifier.
     * @param  lookup        reads the row of an identifier.
     * @return               the option, or {@code null} when nothing is chosen or the viewer may not read the row.
     */
    public static <I> @Nullable FrontendOption optionOf(
        final @Nullable String id, final String labelProperty, final Function<String, I> parse,
        final Function<I, ?> lookup) {

        return FrontendPickerLookup.optionOf(id, labelProperty, parse, lookup);
    }

    /**
     * Returns what a person typed into a search box, ready to match rows by.
     *
     * {@snippet :
     *
     * String typed = FrontendPicker.termOf("  ops "); // "ops"
     * }
     *
     * @param  typed the text as typed, if any.
     * @return       the trimmed text, or {@code null} when nothing was typed and every row matches.
     */
    public static @Nullable String termOf(final @Nullable String typed) {

        if (typed == null || typed.isBlank()) {

            return null;
        }
        return typed.trim();
    }

    private static <T> T instantiate(final Class<T> type, final @Nullable Object id) {

        try {

            final Object builder = type.getMethod(BUILDER).invoke(null);
            final Method setter = setterOf(builder.getClass(), type);
            setter.invoke(builder, id);
            return type.cast(builder.getClass().getMethod(BUILD).invoke(builder));
        } catch (final NoSuchMethodException | IllegalAccessException | InvocationTargetException failure) {

            throw new IllegalStateException(
                type.getName() + " must offer a static builder() with id(...) and build() for a form to reference it.",
                failure);
        }
    }

    private static Method setterOf(final Class<?> builder, final Class<?> type) throws NoSuchMethodException {

        for (final Method method: builder.getMethods()) {

            if (ID.equals(method.getName()) && method.getParameterCount() == 1) {

                return method;
            }
        }
        throw new NoSuchMethodException(type.getName() + ".builder() has no id(...)");
    }
}
