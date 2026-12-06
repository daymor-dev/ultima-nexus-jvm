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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.IntStream;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChildrenAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * The ordered children of a record, edited in place below its form: rows that can be added, edited, moved up or
 * down and removed, stored together by one save.
 *
 * <p>
 * Added below a record's form, and shown only while an existing record is edited - a child belongs to a parent, and a
 * record being created has no id yet: once navigation completes it reads the edited record's id from the form it sits
 * in. The rows are read through the parent's {@link FrontendChildrenAccessor}, one input per editable property of the
 * child. Changes stay on the screen until <em>Save</em>, which stores the whole list in one transaction through the
 * accessor and reads it back, so what is shown after a save is what is stored. A refused list - a child the owner
 * scope or a constraint refuses - surfaces through the application's error handler like any other failed action and
 * stores nothing.
 * </p>
 *
 * {@snippet :
 *
 * add(new ChildrenEditor<>("Shelf", booksAccessor, UUID::fromString));
 * }
 *
 * @param  <I> the parent's id type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
// One method per control of the editor (rows, moves, add, remove, save) and the ids tests find them by.
@SuppressWarnings("PMD.TooManyMethods")
public final class ChildrenEditor<I> extends VerticalLayout implements AfterNavigationObserver {

    /** Prefixes the id of every control of the editor, followed by the collection's name. */
    public static final String ID_PREFIX = "un-children-";

    /** The SpotBugs finding on a field a session does not carry. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** The justification shared by the fields supplied at construction. */
    private static final String SUPPLIED
        = "The accessor and the id reader are non-serializable and are always supplied at construction.";

    /** The justification for the transient row list. */
    private static final String REBUILT = "The rows are read again from the accessor whenever a record is shown.";

    /** The parent entity the collection belongs to, which names its translation key. */
    private final String entity;

    /** Reads and stores the children. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = SUPPLIED)
    private final transient FrontendChildrenAccessor<I> accessor;

    /** Reads the parent's id from the route parameter. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = SUPPLIED)
    private final transient Function<String, I> idOf;

    /** The rows now on screen, in order. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = REBUILT)
    private final transient List<Row> rows = new ArrayList<>();

    /** The parent being edited, empty while none is. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = REBUILT)
    private final transient AtomicReference<I> parent = new AtomicReference<>();

    /**
     * Creates the editor of one parent's collection, hidden until a record is edited.
     *
     * @param entity   the parent entity, which names the collection's translation key.
     * @param accessor reads and stores the children.
     * @param idOf     reads the parent's id from the route parameter.
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = SUPPLIED)
    public ChildrenEditor(
        final String entity, final FrontendChildrenAccessor<I> accessor, final Function<String, I> idOf) {

        super();
        this.entity = entity;
        this.accessor = accessor;
        this.idOf = idOf;
        setVisible(false);
    }

    /**
     * Returns the id of an editor's input.
     *
     * @param  collection the collection's name.
     * @param  index      the row's place in the list, from {@code 0}.
     * @param  field      the child's property name.
     * @return            the id.
     */
    public static String inputId(final String collection, final int index, final String field) {

        return ID_PREFIX + collection + '-' + index + '-' + field;
    }

    /**
     * Returns the id of a row's control.
     *
     * @param  collection the collection's name.
     * @param  index      the row's place in the list, from {@code 0}.
     * @param  control    {@code up}, {@code down} or {@code remove}.
     * @return            the id.
     */
    public static String rowControlId(final String collection, final int index, final String control) {

        return ID_PREFIX + collection + '-' + index + '-' + control;
    }

    /**
     * Returns the id of the control adding a row.
     *
     * @param  collection the collection's name.
     * @return            the id.
     */
    public static String addId(final String collection) {

        return ID_PREFIX + collection + "-add";
    }

    /**
     * Returns the id of the control storing the list.
     *
     * @param  collection the collection's name.
     * @return            the id.
     */
    public static String saveId(final String collection) {

        return ID_PREFIX + collection + "-save";
    }

    /**
     * Follows the form it sits in to the record now edited.
     *
     * @param event the completed navigation.
     */
    @Override
    public void afterNavigation(final AfterNavigationEvent event) {

        final AbstractEntityFormView<?> form = findAncestor(AbstractEntityFormView.class);

        if (form == null) {

            showFor(null);
            return;
        }
        showFor(form.editedId());
    }

    /**
     * Shows the children of the record being edited, or hides the editor while a record is created.
     *
     * @param editId the edited record's id as the route carries it, or {@code null} when creating.
     */
    public void showFor(final @Nullable String editId) {

        rows.clear();
        setVisible(editId != null);

        if (editId == null) {

            parent.set(null);
            removeAll();
            return;
        }
        parent.set(idOf.apply(editId));
        load();
        render();
    }

    private void load() {

        rows.clear();

        accessor.rows(current()).stream().map(this::rowOf).forEach(rows::add);
    }

    private I current() {

        final I current = parent.get();

        if (current == null) {

            throw new IllegalStateException("No record is being edited.");
        }
        return current;
    }

    private Row rowOf(final UiChildRow stored) {

        final Map<String, TextField> inputs = new LinkedHashMap<>();

        accessor.fields().forEach(field -> inputs.put(field.name(), input(field, stored.text(field.name()))));
        return new Row(stored.id(), inputs);
    }

    private static TextField input(final UiChildField field, final String text) {

        final TextField input = new TextField(field.label());
        input.setValue(text);
        input.setRequiredIndicatorVisible(field.required());
        return input;
    }

    private void render() {

        removeAll();
        final String collection = accessor.name();
        add(new H3(VaadinText.resolve(UiEntityText.ofField(entity, collection), accessor.label())));

        IntStream.range(0, rows.size()).forEach(index -> add(rowLayout(collection, index)));
        final Button add = new Button(VaadinText.of(UiText.ADD), event -> {

            rows.add(rowOf(UiChildRow.added(Map.of())));
            render();
        });
        add.setId(addId(collection));
        final Button save = new Button(VaadinText.of(UiText.SAVE), event -> save());
        save.setId(saveId(collection));
        add(new HorizontalLayout(add, save));
    }

    private Component rowLayout(final String collection, final int index) {

        final Row row = rows.get(index);
        final HorizontalLayout layout = new HorizontalLayout();
        layout.setDefaultVerticalComponentAlignment(Alignment.END);

        for (final Map.Entry<String, TextField> input: row.inputs().entrySet()) {

            input.getValue().setId(inputId(collection, index, input.getKey()));
            layout.add(input.getValue());
        }
        layout
            .add(control(rowControlId(collection, index, "up"), UiText.MOVE_UP, index > 0, () -> move(index, -1)),
                control(rowControlId(collection, index, "down"), UiText.MOVE_DOWN, index < rows.size() - 1,
                    () -> move(index, 1)),
                control(rowControlId(collection, index, "remove"), UiText.REMOVE, true, () -> {

                    rows.remove(index);
                    render();
                }));
        return layout;
    }

    private static Button control(final String id, final UiText text, final boolean enabled, final Runnable action) {

        final Button button = new Button(VaadinText.of(text), event -> action.run());
        button.setId(id);
        button.setEnabled(enabled);
        return button;
    }

    private void move(final int index, final int step) {

        final Row moved = rows.remove(index);
        rows.add(index + step, moved);
        render();
    }

    private void save() {

        final List<UiChildRow> submitted = rows.stream().map(ChildrenEditor::submitted).toList();

        accessor.replace(current(), submitted);
        load();
        render();
        Notification.show(VaadinText.of(UiText.CHILDREN_SAVED));
    }

    private static UiChildRow submitted(final Row row) {

        final Map<String, String> values = new LinkedHashMap<>();

        row.inputs().forEach((name, input) -> values.put(name, input.getValue()));
        return new UiChildRow(row.id(), values);
    }

    /**
     * One row on screen: the child it stands for, if stored, and its inputs.
     *
     * @param id     the stored child's identifier, or {@code null} for a row not stored yet.
     * @param inputs the row's inputs, by property name.
     */
    private record Row(@Nullable String id, Map<String, TextField> inputs) {}
}
