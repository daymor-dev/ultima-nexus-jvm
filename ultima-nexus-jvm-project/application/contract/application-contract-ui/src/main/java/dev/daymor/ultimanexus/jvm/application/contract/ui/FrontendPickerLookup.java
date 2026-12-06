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

import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * Reads the related row a picker's submitted identifier names, through the related entity's own read, for a picker
 * that offers only a page of its rows.
 *
 * {@snippet :
 *
 * Team team = FrontendPicker.found(values.get("team"), "team", UUID::fromString, teamService::findById);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendPicker
 * @since  0.9.0
 */
final class FrontendPickerLookup {

    /** The refusal of an identifier that names no row the viewer may choose. */
    private static final String NOT_CHOOSABLE = "'%s' is not a row that can be chosen for %s.";

    /** The status a typed client answers a row that does not exist with. */
    private static final int NOT_FOUND = 404;

    /** The status a typed client answers a row the caller may not read with. */
    private static final int FORBIDDEN = 403;

    private FrontendPickerLookup() {

        // Not instantiable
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
    static <T, I> @Nullable T found(
        final @Nullable String id, final String field, final Function<String, I> parse, final Function<I, T> lookup) {

        if (id == null || id.isBlank()) {

            return null;
        }
        final I identifier = parsed(id, field, parse);

        try {

            return lookup.apply(identifier);
        } catch (final NotFoundException missing) {

            throw refused(id, field, missing);
        } catch (final ClientException failure) {

            if (!reportsUnofferedRow(failure)) {

                throw failure;
            }
            throw refused(id, field, failure);
        }
    }

    // A typed client reports an absent row and one the caller may not read as a status; any other failure is not
    // about the row and stays what it was.
    private static boolean reportsUnofferedRow(final ClientException failure) {

        final Integer status = failure.status();
        return status != null && (status == NOT_FOUND || status == FORBIDDEN);
    }

    private static <I> I parsed(final String id, final String field, final Function<String, I> parse) {

        try {

            return parse.apply(id);
        } catch (final IllegalArgumentException malformed) {

            throw refused(id, field, malformed);
        }
    }

    private static InvalidInputException refused(final String id, final String field, final Exception cause) {

        return new InvalidInputException(NOT_CHOOSABLE.formatted(id, field), cause);
    }

    static InvalidInputException refused(final String id, final String field) {

        return new InvalidInputException(NOT_CHOOSABLE.formatted(id, field));
    }

    /**
     * Returns the option of the row an identifier names, or nothing when the viewer may not read it.
     *
     * @param  <I>           the identifier type of the related entity.
     * @param  id            the identifier.
     * @param  labelProperty the property naming a row, or an empty string for its identifier.
     * @param  parse         turns the text into the identifier.
     * @param  lookup        reads the row of an identifier.
     * @return               the option, or {@code null}.
     */
    static <I> @Nullable FrontendOption optionOf(
        final @Nullable String id, final String labelProperty, final Function<String, I> parse,
        final Function<I, ?> lookup) {

        final Object row;

        try {

            row = found(id, labelProperty, parse, lookup);
        } catch (final InvalidInputException refused) {

            return null;
        }

        if (row == null) {

            return null;
        }
        return FrontendOptions.of(List.of(row), labelProperty).stream().findFirst().orElse(null);
    }
}
