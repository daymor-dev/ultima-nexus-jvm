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

import java.io.Serial;
import java.util.List;
import java.util.Map;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.OptionalParameter;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPrivacyAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.SubjectRowView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * The page showing everything an application holds about one data subject.
 *
 * <p>
 * A privacy request is answered by a person, not a machine: someone has to
 * look at what is held and decide. This view is that surface — one row per
 * entity holding the subject's data, showing which entity it came from and
 * what values it holds.
 * </p>
 *
 * <p>
 * The subject is taken from the route parameter, so the view is mapped at
 * {@code privacy/:subjectId} and {@link HasUrlParameter} delivers the
 * identifier before it renders. It reads through the neutral accessor, so
 * the same page works whether the data comes from an in-process port or a
 * typed client over HTTP.
 * </p>
 *
 * {@snippet :
 * @Route("privacy/:subjectId")
 * public class CustomerPrivacyView extends AbstractSubjectPrivacyView {
 *
 *     public CustomerPrivacyView(final CustomerPrivacyFrontendAccessor accessor) {
 *
 *         super(accessor);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendPrivacyAccessor
 * @since  0.9.0
 */
public abstract class AbstractSubjectPrivacyView extends VerticalLayout implements HasUrlParameter<String> {

    /** The stable DOM id of the subject-data grid, for tests and styling. */
    public static final String PRIVACY_GRID_ID = "un-privacy-grid";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** Justification for the transient seams a view is always reconstructed with rather than deserialized. */
    private static final String RECONSTRUCTED_REASON
        = "The field holds non-serializable collaborators or route state; a privacy page is always reconstructed "
            + "with its accessor and route rather than restored by deserialization, so the field is never read from "
            + "a deserialized instance.";

    /** The grid of entities holding the subject's data. */
    private final Grid<SubjectRowView> grid = new Grid<>();

    /** The neutral read the page is populated from. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private final transient FrontendPrivacyAccessor accessor;

    /** The subject whose data is shown, taken from the route before the view renders. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private transient @Nullable String subjectId;

    /**
     * Creates a privacy page over the given accessor.
     *
     * @param privacyAccessor the neutral subject-data read.
     */
    @SuppressWarnings({
        "this-escape", "PMD.ConstructorCallsOverridableMethod"
    })
    protected AbstractSubjectPrivacyView(final FrontendPrivacyAccessor privacyAccessor) {

        super();
        this.accessor = privacyAccessor;
        grid.setId(PRIVACY_GRID_ID);
        grid.addColumn(SubjectRowView::entityType).setHeader(VaadinText.of(UiOpsText.HELD_BY)).setAutoWidth(true);
        grid.addColumn(SubjectRowView::entityId).setHeader(VaadinText.of(UiText.RECORD)).setAutoWidth(true);
        grid.addColumn(AbstractSubjectPrivacyView::renderValues)
            .setHeader(VaadinText.of(UiOpsText.VALUES))
            .setAutoWidth(true);
        add(grid);
    }

    @Override
    public void setParameter(final BeforeEvent event, @OptionalParameter final @Nullable String parameter) {

        subjectId = parameter;
        refresh();
    }

    /**
     * Reloads the page from the accessor.
     *
     * <p>
     * Shows nothing rather than failing when the route carried no subject:
     * a page reached without an identifier has no request to answer, which
     * is a different situation from holding nothing about a person.
     * </p>
     */
    protected final void refresh() {

        final String current = subjectId;

        if (current == null) {

            grid.setItems(List.of());
            return;
        }
        grid.setItems(accessor.findSubjectData(current));
    }

    /**
     * Returns the rendered form of a row's values.
     *
     * @param  row the row being rendered.
     * @return     the values as {@code name=value} pairs.
     */
    private static String renderValues(final SubjectRowView row) {

        return row.values()
            .entrySet()
            .stream()
            .map(AbstractSubjectPrivacyView::renderEntry)
            .reduce((left, right) -> left + ", " + right)
            .orElse("");
    }

    private static String renderEntry(final Map.Entry<String, @Nullable Object> entry) {

        return entry.getKey() + "=" + entry.getValue();
    }
}
