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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChildrenAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * The server half of the htmx ordered-children editor: reads the rows a posted form carries, applies the one action the
 * viewer pressed, and builds the model the editor fragment renders.
 *
 * <p>
 * The editor is a form whose every row posts its identifier and inputs as {@code row[<index>].<name>}, and whose
 * buttons all post {@code un-action}: {@code add}, {@code save}, or {@code up:<index>}, {@code down:<index>} and
 * {@code remove:<index>}. The page holds no state of its own - there is no script and no session - so each request
 * carries the whole working list: the server applies the action to it and renders the list again, and only
 * {@code save} stores it. Nothing the browser posts is trusted: a row naming an identifier the parent does not have is
 * refused when the list is stored, and an action it does not know is refused as invalid input.
 * </p>
 *
 * {@snippet :
 *
 * HtmxChildrenSubmission submission = HtmxChildren.read(params, accessor.fields());
 *
 * if (submission.save()) {
 *
 *     accessor.replace(id, submission.rows());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HtmxChildren {

    /** The view name of the editor partial an edit page loads. */
    public static final String FRAGMENT = "ultima-nexus-frontend/children :: children";

    /** The model key carrying the editor. */
    public static final String MODEL_KEY = "unChildren";

    /** The path segment, below a record's id, the editors are served under. */
    public static final String SEGMENT = "/children/";

    /** The request parameter carrying the action the viewer pressed. */
    public static final String ACTION_PARAM = "un-action";

    /** The name a row's identifier is posted under. */
    private static final String ID = "id";

    /** The action adding an empty row. */
    private static final String ADD = "add";

    /** The action storing the list. */
    private static final String SAVE = "save";

    /** The action moving a row towards the start. */
    private static final String UP = "up";

    /** The action moving a row towards the end. */
    private static final String DOWN = "down";

    /** The action removing a row. */
    private static final String REMOVE = "remove";

    /** The start of a message refusing an action. */
    private static final String NOT_VALID = "The action is not valid: ";

    /** A posted cell: {@code row[<index>].<name>}. */
    private static final Pattern CELL = Pattern.compile("^row\\[(\\d+)]\\.(.+)$");

    private HtmxChildren() {

        // Not instantiable
    }

    /**
     * Reads the working list a posted editor carries and applies the action the viewer pressed to it.
     *
     * @param  params the posted parameters.
     * @param  fields the inputs of a row; any other cell is ignored.
     * @return        the list as it is now, and whether it is to be stored.
     */
    public static HtmxChildrenSubmission read(final Map<String, String> params, final List<UiChildField> fields) {

        final Map<Integer, Map<String, String>> cells = new TreeMap<>();

        for (final Map.Entry<String, String> param: params.entrySet()) {

            final Matcher cell = CELL.matcher(param.getKey());

            if (cell.matches()) {

                put(cells, Integer.parseInt(cell.group(1)), cell.group(2), param.getValue());
            }
        }
        final List<UiChildRow> rows = cells.values().stream().map(row -> rowOf(row, fields)).toList();

        return act(rows, params.getOrDefault(ACTION_PARAM, ""));
    }

    /**
     * Builds the editor the fragment renders, with its labels translated.
     *
     * @param  resolver the resolver the heading is looked up through.
     * @param  entity   the parent entity's simple name.
     * @param  accessor the parent's collection accessor.
     * @param  path     where the editor posts.
     * @param  rows     the rows to show.
     * @return          the editor.
     */
    public static HtmxChildrenView view(
        final UiTextResolver resolver, final String entity, final FrontendChildrenAccessor<?> accessor,
        final String path, final List<UiChildRow> rows) {

        return new HtmxChildrenView(accessor.name(),
            resolver.resolve(UiEntityText.ofField(entity, accessor.name()), accessor.label()), path, accessor.fields(),
            rows, false);
    }

    /**
     * Builds the editor right after the list was stored, which says so.
     *
     * @param  resolver the resolver the heading is looked up through.
     * @param  entity   the parent entity's simple name.
     * @param  accessor the parent's collection accessor.
     * @param  path     where the editor posts.
     * @param  rows     the rows as stored.
     * @return          the editor.
     */
    public static HtmxChildrenView savedView(
        final UiTextResolver resolver, final String entity, final FrontendChildrenAccessor<?> accessor,
        final String path, final List<UiChildRow> rows) {

        final HtmxChildrenView shown = view(resolver, entity, accessor, path, rows);

        return new HtmxChildrenView(shown.name(), shown.label(), shown.path(), shown.fields(), shown.rows(), true);
    }

    private static void put(
        final Map<Integer, Map<String, String>> cells, final int index, final String name, final String value) {

        cells.computeIfAbsent(index, key -> new TreeMap<>()).put(name, value);
    }

    private static UiChildRow rowOf(final Map<String, String> cells, final List<UiChildField> fields) {

        final Map<String, String> values = new TreeMap<>();

        for (final UiChildField field: fields) {

            values.put(field.name(), cells.getOrDefault(field.name(), ""));
        }
        final String id = cells.getOrDefault(ID, "");

        if (id.isBlank()) {

            return UiChildRow.added(values);
        }
        return new UiChildRow(id, values);
    }

    private static HtmxChildrenSubmission act(final List<UiChildRow> posted, final String action) {

        final List<UiChildRow> rows = new ArrayList<>(posted);

        if (SAVE.equals(action)) {

            return new HtmxChildrenSubmission(rows, true);
        }

        if (ADD.equals(action)) {

            rows.add(UiChildRow.added(Map.of()));
        } else if (!action.isEmpty()) {

            moveOrRemove(rows, action);
        }
        return new HtmxChildrenSubmission(rows, false);
    }

    private static void moveOrRemove(final List<UiChildRow> rows, final String action) {

        final int colon = action.indexOf(':');

        if (colon < 0) {

            throw new InvalidInputException(NOT_VALID + action);
        }
        final int index = indexOf(action, colon, rows.size());

        switch (action.substring(0, colon)) {

            case UP -> move(rows, index, -1);

            case DOWN -> move(rows, index, 1);

            case REMOVE -> rows.remove(index);

            default -> throw new InvalidInputException(NOT_VALID + action);
        }
    }

    private static void move(final List<UiChildRow> rows, final int index, final int step) {

        final int target = index + step;

        if (target >= 0 && target < rows.size()) {

            Collections.swap(rows, index, target);
        }
    }

    private static int indexOf(final String action, final int colon, final int size) {

        final int index;

        try {

            index = Integer.parseInt(action.substring(colon + 1));
        } catch (final NumberFormatException ex) {

            throw new InvalidInputException(NOT_VALID + action, ex);
        }

        if (index < 0 || index >= size) {

            throw new InvalidInputException(NOT_VALID + action);
        }
        return index;
    }
}
