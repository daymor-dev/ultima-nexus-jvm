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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Turns the rows of a related entity into the values a list filter offers.
 *
 * <p>
 * A generated list reads the related rows through that entity's own service or client, whose row type depends on how
 * that entity is generated — a record whose components are its accessors, or a class with getters. The two are told
 * apart here, when the rows are read, rather than when the list is generated, where the related entity's shape is not
 * known. The label is the property {@code @UiField(optionLabel)} names; without one, the identifier is the label.
 * </p>
 *
 * {@snippet :
 *
 * List<FrontendOption> teams = FrontendOptions.of(teamService.findAll(), "name");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendOptions {

    /** The property every row is identified by. */
    private static final String ID = "id";

    private FrontendOptions() {

        // Not instantiable
    }

    /**
     * Returns one option per row, labelled by the named property.
     *
     * @param  rows          the related rows.
     * @param  labelProperty the property naming a row, or an empty string for its identifier.
     * @return               the options, in the rows' order; a row without an identifier is left out.
     */
    public static List<FrontendOption> of(final List<?> rows, final String labelProperty) {

        final List<FrontendOption> options = new ArrayList<>(rows.size());

        for (final Object row: rows) {

            final Object id = read(row, ID);

            if (id != null) {

                options.add(new FrontendOption(id.toString(), labelOf(row, labelProperty, id)));
            }
        }
        return List.copyOf(options);
    }

    /**
     * Returns one option per constant of an enum, identified and labelled by the constant's name.
     *
     * {@snippet :
     *
     * List<FrontendOption> severities = FrontendOptions.of(Severity.class);
     * }
     *
     * @param  <E>  the enum type.
     * @param  type the enum class.
     * @return      the options, in declaration order.
     */
    public static <E extends Enum<E>> List<FrontendOption> of(final Class<E> type) {

        final List<FrontendOption> options = new ArrayList<>();

        for (final E constant: type.getEnumConstants()) {

            options.add(new FrontendOption(constant.name(), constant.name()));
        }
        return List.copyOf(options);
    }

    /**
     * Returns the identifier a related row carries, as the text a form submits for it.
     *
     * {@snippet :
     *
     * String id = FrontendOptions.idOf(ticket.getTeam()); // "3f6e..." or null when no team is chosen
     * }
     *
     * @param  row the related row, or {@code null} when nothing is chosen.
     * @return     the identifier, or {@code null} when the row is absent or has none.
     */
    public static @Nullable String idOf(final @Nullable Object row) {

        final Object id = identifierOf(row);

        if (id == null) {

            return null;
        }
        return id.toString();
    }

    /**
     * Returns the identifier a related row carries, as the value it is stored with.
     *
     * {@snippet :
     *
     * Object id = FrontendOptions.identifierOf(teamResponse); // a UUID
     * }
     *
     * @param  row the related row, or {@code null} when nothing is chosen.
     * @return     the identifier, or {@code null} when the row is absent or has none.
     */
    public static @Nullable Object identifierOf(final @Nullable Object row) {

        if (row == null) {

            return null;
        }
        return read(row, ID);
    }

    private static String labelOf(final Object row, final String labelProperty, final Object id) {

        if (labelProperty.isEmpty()) {

            return id.toString();
        }
        return Objects.toString(read(row, labelProperty), id.toString());
    }

    private static @Nullable Object read(final Object row, final String property) {

        final Method accessor = accessorOf(row.getClass(), property);
        // A row type the application declares non-public is still a row to read.
        accessor.trySetAccessible();

        try {

            return accessor.invoke(row);
        } catch (final IllegalAccessException | InvocationTargetException failure) {

            throw new IllegalStateException("Could not read '" + property + "' of " + row.getClass().getName(),
                failure);
        }
    }

    // A record's component accessor bears the property's name; a class exposes a getter.
    private static Method accessorOf(final Class<?> type, final String property) {

        final String capitalized = property.substring(0, 1).toUpperCase(Locale.ROOT) + property.substring(1);
        final Set<String> names = Set.of(property, "get" + capitalized, "is" + capitalized);

        for (final Method method: type.getMethods()) {

            if (method.getParameterCount() == 0 && names.contains(method.getName())) {

                return method;
            }
        }
        throw new IllegalArgumentException(
            type.getName() + " has no readable property '" + property + "' to label a filter value with.");
    }
}
