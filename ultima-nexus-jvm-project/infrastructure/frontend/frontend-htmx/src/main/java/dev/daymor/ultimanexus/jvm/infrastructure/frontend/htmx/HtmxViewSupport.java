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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendHistoryAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * Builds the Thymeleaf model for the shared htmx list and form fragments.
 *
 * <p>
 * A generated {@code {Entity}HtmxController} keeps its handlers thin by mapping
 * the routes and delegating model construction here. This support turns an
 * entity list plus its columns into table rows, and a set of fields plus an
 * optional existing entity into labelled inputs, so the shared fragments render
 * any entity without an entity-specific template. The base owns the rendering
 * decisions; the generated controller owns only the routing and the typed
 * request assembly.
 * </p>
 *
 * <p>
 * The class is a façade over the fragment model shapes, so it names each of
 * their element types by design; the action concern is delegated whole to
 * {@link HtmxUiActions} rather than spread across the builders.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> model = HtmxViewSupport.listModel("Blog posts", "/blog-posts", accessor, columns);
 * // hand model to the "ultima-nexus-frontend/list" view, which decorates the shared layout
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class HtmxViewSupport {

    /** The shared list template and fragment reference. */
    public static final String LIST_VIEW = "ultima-nexus-frontend/list";

    /** The shared form template and fragment reference. */
    public static final String FORM_VIEW = "ultima-nexus-frontend/form";

    /** The view name of the options partial a searching drop-down is refilled with. */
    public static final String PICKER_OPTIONS_VIEW = FORM_VIEW + " :: pickerOptions";

    /** The view name of the partial refreshing the fields shown with a relationship. */
    public static final String DEPENDENTS_VIEW = FORM_VIEW + " :: dependents";

    /** The path segment, under the entity base, a searching drop-down asks for matching rows at. */
    public static final String PICKER_SEGMENT = "/form/picker/";

    /** The path segment, under the entity base, the fields shown with a relationship are fetched at. */
    public static final String SHOWN_WITH_SEGMENT = "/form/shown-with/";

    /** The request parameter carrying what the viewer typed in a searching drop-down. */
    public static final String SEARCH_PARAM = "un-q";

    /** The view name of the uploads partial an edit page loads. */
    public static final String ATTACHMENTS_VIEW = "ultima-nexus-frontend/attachments :: attachments";

    /** The shared content-page template and fragment reference. */
    public static final String CONTENT_VIEW = "ultima-nexus-frontend/content";

    /** The shared audit-history timeline template and fragment reference. */
    public static final String HISTORY_VIEW = "ultima-nexus-frontend/history";

    /** The model key carrying the page title. */
    static final String TITLE_KEY = "title";

    /** The model key carrying the table rows. */
    static final String ROWS_KEY = "rows";

    /** The model key carrying the table column headers. */
    static final String HEADERS_KEY = "headers";

    /** The row key saying whether the viewer may write the row. */
    static final String WRITABLE_KEY = "writable";

    /** The model key carrying the entity route base. */
    static final String BASE_PATH_KEY = "basePath";

    /** The model key carrying the form's submit-target path. */
    static final String ACTION_KEY = "action";

    /** The model key carrying a change or block kind. */
    private static final String KIND_KEY = "kind";

    /** The rendered author of a change with no authenticated principal. */
    private static final String SYSTEM_AUTHOR = "system";

    /** The model key carrying the change-feed path a live list connects to, empty when not live. */
    private static final String LIVE_STREAM_PATH_KEY = "liveStreamPath";

    private HtmxViewSupport() {

        // Not instantiable
    }

    /**
     * Builds the model for the list fragment.
     *
     * @param  <M>      the entity model type
     * @param  <I>      the identifier type
     * @param  title    the page title
     * @param  basePath the entity's route base
     * @param  accessor the data operations backing the list
     * @param  columns  the columns to render
     * @return          the Thymeleaf model
     */
    public static <M, I> Map<String, Object> listModel(
        final String title, final String basePath, final FrontendDataAccessor<M, I> accessor,
        final List<HtmxColumn<M>> columns) {

        return listModel(title, basePath, accessor, columns, List.of());
    }

    /**
     * Builds the model for the list fragment, offering the view-level
     * actions the neutral UI model declares.
     *
     * <p>
     * The actions are resolved through {@link HtmxUiActions}, so a kind the
     * template has never seen renders from its resolved control shape
     * rather than needing a template change.
     * </p>
     *
     * @param  <M>      the entity model type
     * @param  <I>      the identifier type
     * @param  title    the page title
     * @param  basePath the entity's route base
     * @param  accessor the data accessor the rows are read through
     * @param  columns  the columns to render
     * @param  actions  the view-level actions to offer
     * @return          the Thymeleaf model
     */
    public static <M, I> Map<String, Object> listModel(
        final String title, final String basePath, final FrontendDataAccessor<M, I> accessor,
        final List<HtmxColumn<M>> columns, final List<UiAction> actions) {

        return listModel(title, basePath, accessor, columns, actions, "");
    }

    /**
     * Builds the model for the list fragment, additionally connecting the list to a
     * change-feed endpoint so it live-updates over Server-Sent Events.
     *
     * <p>
     * When {@code liveStreamPath} is non-empty the list fragment installs the htmx
     * Server-Sent-Events extension pointed at that path and reloads itself on each
     * change event; an empty path renders a static list. The reload re-reads the
     * rows through the accessor rather than trusting a pushed row, so a burst of
     * changes coalesces into one refresh.
     * </p>
     *
     * @param  <M>            the entity model type
     * @param  <I>            the identifier type
     * @param  title          the page title
     * @param  basePath       the entity's route base
     * @param  accessor       the data accessor the rows are read through
     * @param  columns        the columns to render
     * @param  actions        the view-level actions to offer
     * @param  liveStreamPath the change-feed path the list connects to, empty for a
     *                        static list
     * @return                the Thymeleaf model
     */
    public static <M, I> Map<String, Object> listModel(
        final String title, final String basePath, final FrontendDataAccessor<M, I> accessor,
        final List<HtmxColumn<M>> columns, final List<UiAction> actions, final String liveStreamPath) {

        return listModel(title, basePath, accessor, columns, actions, liveStreamPath, entity -> true);
    }

    /**
     * Builds the model for the list fragment, offering each row's Edit and Delete
     * only where the viewer may write that row.
     *
     * <p>
     * An owned entity's generated controller passes the ownership rule here, so a
     * row the server would answer "not found" for shows no write action at all
     * rather than one that ends in a refusal. Every other list passes a predicate
     * accepting every row.
     * </p>
     *
     * {@snippet :
     *
     * UiViewer viewer = viewers.currentViewer();
     *
     * Map<String, Object> model = HtmxViewSupport.listModel("Memos", "/ui/memos", accessor, columns, List.of(), "",
     *     memo -> OWNERSHIP.canWrite(viewer, memo.getOwner()));
     * }
     *
     * @param  <M>            the entity model type
     * @param  <I>            the identifier type
     * @param  title          the page title
     * @param  basePath       the entity's route base
     * @param  accessor       the data accessor the rows are read through
     * @param  columns        the columns to render
     * @param  actions        the view-level actions to offer
     * @param  liveStreamPath the change-feed path the list connects to, empty for a
     *                        static list
     * @param  rowWritable    whether the viewer may write a row
     * @return                the Thymeleaf model
     */
    public static <M, I> Map<String, Object> listModel(
        final String title, final String basePath, final FrontendDataAccessor<M, I> accessor,
        final List<HtmxColumn<M>> columns, final List<UiAction> actions, final String liveStreamPath,
        final Predicate<M> rowWritable) {

        final List<String> headers = new ArrayList<>();

        for (final HtmxColumn<M> column: columns) {

            headers.add(column.header());
        }
        final List<Map<String, Object>> rows = new ArrayList<>();

        for (final M entity: accessor.findAllOrdered()) {

            final Map<String, Object> row = rowOf(entity, accessor, columns);
            row.put(WRITABLE_KEY, rowWritable.test(entity));
            rows.add(row);
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(TITLE_KEY, title);
        model.put(BASE_PATH_KEY, basePath);
        model.put(HEADERS_KEY, headers);
        model.put(ROWS_KEY, rows);
        model.put(LIVE_STREAM_PATH_KEY, liveStreamPath);
        HtmxUiActions.contribute(model, actions, basePath);
        return model;
    }

    /**
     * Builds the model for the form fragment.
     *
     * <p>
     * The {@code action} is the path the form submits to: the entity base for a
     * create, or the entity's identified path for an edit — so one fragment serves
     * both without an entity-specific template.
     * </p>
     *
     * @param  <M>      the entity model type
     * @param  title    the page title
     * @param  basePath the entity's route base
     * @param  action   the path the form submits to (create base or edit path)
     * @param  fields   the fields to render
     * @param  existing the entity being edited, or {@code null} when creating
     * @return          the Thymeleaf model
     */
    public static <M> Map<String, Object> formModel(
        final String title, final String basePath, final String action, final List<HtmxField<M>> fields,
        final @Nullable M existing) {

        return HtmxForms.formModel(title, basePath, action, fields, existing);
    }

    /**
     * Builds the model for the options a searching drop-down is refilled with.
     *
     * <p>
     * The rows are the ones the field's own search finds for what was typed, so the viewer is offered only rows the
     * related entity lets them read. The row the field already holds stays among them.
     * </p>
     *
     * {@snippet :
     *
     * model.addAllAttributes(HtmxViewSupport.pickerModel(fields, "team", "ops", "42"));
     * }
     *
     * @param  <M>               the entity model type
     * @param  fields            the form's fields
     * @param  name              the drop-down's field name
     * @param  term              what the viewer typed
     * @param  current           the identifier of the row the field holds, empty when none
     * @return                   the Thymeleaf model
     * @throws NotFoundException when the form has no searching drop-down of that name
     */
    public static <M> Map<String, Object> pickerModel(
        final List<HtmxField<M>> fields, final String name, final String term, final String current) {

        return HtmxOptions.pickerModel(fields, name, term, current);
    }

    /**
     * Builds the model for the fields shown with a relationship, as the form's current values leave them.
     *
     * <p>
     * A field shown with a relationship is on the form only while the relationship has a value, so choosing or
     * clearing one asks the server for these fields: each is answered as a replacement of itself, filled with the
     * value the viewer had entered, and absent from the form when the relationship is empty, so a hidden field
     * submits nothing.
     * </p>
     *
     * {@snippet :
     *
     * model.addAllAttributes(HtmxViewSupport.dependentsModel("/tickets", fields, "team", submitted));
     * }
     *
     * @param  <M>       the entity model type
     * @param  basePath  the entity's route base
     * @param  fields    the form's fields
     * @param  relation  the relationship that was changed
     * @param  submitted the form's current values by field name
     * @return           the Thymeleaf model
     */
    public static <M> Map<String, Object> dependentsModel(
        final String basePath, final List<HtmxField<M>> fields, final String relation,
        final Map<String, String> submitted) {

        return HtmxForms.dependentsModel(basePath, fields, relation, submitted);
    }

    /**
     * Builds the model for the content fragment of a declared content page.
     *
     * @param  title  the page title
     * @param  blocks the ordered content blocks
     * @return        the Thymeleaf model
     */
    public static Map<String, Object> contentModel(final String title, final List<HtmxContentBlock> blocks) {

        final List<Map<String, Object>> rendered = new ArrayList<>();

        for (final HtmxContentBlock block: blocks) {

            rendered.add(blockOf(block));
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(TITLE_KEY, title);
        model.put("blocks", rendered);
        return model;
    }

    /**
     * Builds the model for the audit-history timeline fragment of one
     * entity.
     *
     * @param  <I>            the identifier type
     * @param  title          the page title
     * @param  basePath       the entity's route base
     * @param  accessor       the neutral audit-trail read
     * @param  id             the identifier of the audited entity
     * @param  liveStreamPath the server-sent-events path the timeline
     *                        reloads on, or empty when the entity exposes no
     *                        live feed
     * @return                the Thymeleaf model
     */
    public static <I> Map<String, Object> historyModel(
        final String title, final String basePath, final FrontendHistoryAccessor<I> accessor, final I id,
        final String liveStreamPath) {

        final List<Map<String, Object>> rows = new ArrayList<>();

        for (final HistoryRevisionView revision: accessor.findRevisions(id)) {

            rows.add(revisionRow(revision));
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(TITLE_KEY, title);
        model.put(BASE_PATH_KEY, basePath);
        model.put(ROWS_KEY, rows);
        model.put(LIVE_STREAM_PATH_KEY, liveStreamPath);
        return model;
    }

    private static Map<String, Object> revisionRow(final HistoryRevisionView revision) {

        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("revision", revision.revision());
        row.put(KIND_KEY, revision.kind().name());
        row.put("changedBy", changedByOrSystem(revision));
        row.put("changedAt", String.valueOf(revision.changedAt()));
        row.put("state", renderState(revision));
        return row;
    }

    private static String changedByOrSystem(final HistoryRevisionView revision) {

        final String changedBy = revision.changedBy();

        if (changedBy == null) {

            return SYSTEM_AUTHOR;
        }
        return changedBy;
    }

    private static String renderState(final HistoryRevisionView revision) {

        final StringBuilder rendered = new StringBuilder();

        for (final Map.Entry<String, @Nullable Object> field: revision.state().entrySet()) {

            if (rendered.length() > 0) {

                rendered.append(", ");
            }
            rendered.append(field.getKey()).append('=').append(field.getValue());
        }
        return rendered.toString();
    }

    private static Map<String, Object> blockOf(final HtmxContentBlock block) {

        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put(KIND_KEY, block.kind());
        entry.put("text", block.text());
        return entry;
    }

    static <M, I> Map<String, Object> rowOf(
        final M entity, final FrontendDataAccessor<M, I> accessor, final List<HtmxColumn<M>> columns) {

        final List<String> cells = new ArrayList<>();

        for (final HtmxColumn<M> column: columns) {

            cells.add(render(column.value().apply(entity)));
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", render(accessor.idOf(entity)));
        row.put("cells", cells);
        return row;
    }

    private static String render(final @Nullable Object value) {

        if (value == null) {

            return "";
        }
        return value.toString();
    }
}
