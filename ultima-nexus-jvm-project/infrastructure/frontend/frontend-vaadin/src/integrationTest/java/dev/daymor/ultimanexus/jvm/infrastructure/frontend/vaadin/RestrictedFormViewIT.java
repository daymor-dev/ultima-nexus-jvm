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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the generated Vaadin form follows an entity's
 * restricted fields in a real UI session: what it shows each viewer, and what it
 * lets each viewer write.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFormViewIT extends BrowserlessTest {

    /** The employee each payroll names. */
    private static final String EMPLOYEE = "Jane";

    /** The restricted, required field. */
    private static final String SALARY = "salary";

    /** The name an edit renames the employee to. */
    private static final String EDITED_NAME = "Joan";

    /** The restricted field's label. */
    private static final String SALARY_LABEL = "Salary";

    /** The unrestricted field. */
    private static final String EMPLOYEE_NAME = "employeeName";

    /** The role admitted to write the salary. */
    private static final String PAYROLL = "PAYROLL";

    /** The salary a privileged viewer enters. */
    private static final String SALARY_VALUE = "50000";

    /** The id the edited payroll carries. */
    private static final String PAYROLL_ID = "payroll-1";

    /** The field a viewer without ADMIN is shown masked. */
    private static final String TAX_ID = "taxId";

    /** The role reading the tax id in full. */
    private static final String ADMIN = "ADMIN";

    /** What a viewer without ADMIN is shown of the stored tax id. */
    private static final String MASKED_TAX_ID = "***6789";

    /** A viewer holding the role. */
    private static final UiViewer PAYROLL_CLERK = UiViewer.signedIn("jane", Set.of(PAYROLL));

    /** A viewer holding none of it. */
    private static final UiViewer LISTENER = UiViewer.signedIn("joe", Set.of("LISTENER"));

    /** The entity's restricted fields. */
    private static final RestrictedFieldWrites WRITES
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)),
            List.of(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LAST_FOUR)));

    @Test
    void shouldCreateWithTheSalaryWhenTheViewerHoldsItsRole() {

        final PayrollFormView form = show(PAYROLL_CLERK);
        test(input(EMPLOYEE_NAME)).setValue(EMPLOYEE);
        test(input(SALARY)).setValue(SALARY_VALUE);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement()
            .satisfies(values -> assertThat(values).containsEntry(SALARY, SALARY_VALUE));
    }

    @Test
    void shouldReportTheMissingSalaryAndWriteNothingWhenTheCreateLeavesItBlank() {

        final PayrollFormView form = show(PAYROLL_CLERK);
        test(input(EMPLOYEE_NAME)).setValue(EMPLOYEE);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).isEmpty();
        assertThat(find(Notification.class).exists()).isTrue();
    }

    @Test
    void shouldExplainAndOfferNoCreateWhenTheViewerLacksTheRole() {

        final PayrollFormView form = show(LISTENER);

        assertThat(find(TextField.class).withId(AbstractEntityFormView.INPUT_ID_PREFIX + SALARY).exists()).isFalse();
        assertThat(find(Span.class).id(RestrictedFormGate.CREATE_BLOCKED_ID).getText()).contains(SALARY_LABEL);
        assertThat(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID).isEnabled()).isFalse();
        assertThat(form.created).isEmpty();
    }

    @Test
    void shouldUpdateWithoutTheSalaryEvenWhenHiddenValueIsForcedIn() {

        final PayrollFormView form = show(LISTENER);
        form.setParameter(null, PAYROLL_ID);
        final TextField hiddenSalary
            = (TextField) inputById(form, AbstractEntityFormView.INPUT_ID_PREFIX + SALARY).orElseThrow();
        hiddenSalary.setValue("1");

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.updated).singleElement()
            .satisfies(values -> assertThat(values).doesNotContainKey(SALARY).containsKey(EMPLOYEE_NAME));
    }

    @Test
    void shouldSaveAnEditWithoutTheMaskedFieldSoTheStoredValueIsKept() {

        final PayrollFormView form = show(PAYROLL_CLERK);
        form.setParameter(null, PAYROLL_ID);
        test(input(EMPLOYEE_NAME)).setValue(EDITED_NAME);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(find(TextField.class).withId(AbstractEntityFormView.INPUT_ID_PREFIX + TAX_ID).exists()).isFalse();
        assertThat(form.updated).singleElement()
            .satisfies(
                values -> assertThat(values).containsEntry(EMPLOYEE_NAME, EDITED_NAME).doesNotContainKey(TAX_ID));
    }

    @Test
    void shouldSubmitTheFieldFromAnEditingViewerWhoReadsItInFull() {

        final PayrollFormView form = show(UiViewer.signedIn("ada", Set.of(PAYROLL, ADMIN)));
        form.setParameter(null, PAYROLL_ID);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.updated).singleElement()
            .satisfies(values -> assertThat(values).containsEntry(TAX_ID, MASKED_TAX_ID));
    }

    @Test
    void shouldRefuseCreateCarryingTheMaskTheViewerWouldBeShown() {

        final PayrollFormView form = show(PAYROLL_CLERK);
        test(input(EMPLOYEE_NAME)).setValue(EMPLOYEE);
        test(input(SALARY)).setValue(SALARY_VALUE);
        test(input(TAX_ID)).setValue(MASKED_TAX_ID);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).isEmpty();
        assertThat(find(Notification.class).exists()).isTrue();
    }

    private static PayrollFormView show(final UiViewer viewer) {

        final PayrollFormView form = new PayrollFormView(viewer);
        UI.getCurrent().add(form);
        return form;
    }

    private TextField input(final String field) {

        return find(TextField.class).id(AbstractEntityFormView.INPUT_ID_PREFIX + field);
    }

    // The query API skips hidden components, which is exactly the state these cases assert on,
    // so the tree is walked directly.
    private static Optional<Component> inputById(final Component root, final String id) {

        if (root.getId().filter(id::equals).isPresent()) {

            return Optional.of(root);
        }
        return root.getChildren().map(child -> inputById(child, id)).flatMap(Optional::stream).findFirst();
    }

    /**
     * A payroll as the form edits it.
     *
     * @param employeeName the employee the payroll names.
     * @param salary       the salary, {@code null} when not set.
     * @param taxId        the tax id as the viewer is shown it, {@code null} when not set.
     */
    private record Payroll(String employeeName, @Nullable String salary, @Nullable String taxId) {}

    /** A form over the payroll, recording what each save would have written. */
    private static final class PayrollFormView extends AbstractEntityFormView<Payroll> {

        @Serial
        private static final long serialVersionUID = 1L;

        /** The values each create submitted. */
        private final List<Map<String, @Nullable String>> created;

        /** The values each update submitted. */
        private final List<Map<String, @Nullable String>> updated;

        PayrollFormView(final UiViewer viewer) {

            this(viewer, new ArrayList<>(), new ArrayList<>());
        }

        private PayrollFormView(
            final UiViewer viewer, final List<Map<String, @Nullable String>> created,
            final List<Map<String, @Nullable String>> updated) {

            super(
                List.of(new FrontendFormField<>(EMPLOYEE_NAME, "Employee Name", true, Payroll::employeeName),
                    new FrontendFormField<>(SALARY, SALARY_LABEL, true, Payroll::salary),
                    new FrontendFormField<>(TAX_ID, "Tax Id", true, Payroll::taxId)),
                created::add, (id, values) -> updated.add(values),
                id -> new Payroll(EMPLOYEE, SALARY_VALUE, MASKED_TAX_ID), () -> {

                    // Cancelling navigates nowhere in these cases.
                });
            this.created = created;
            this.updated = updated;
            enableRestrictedWrites(new RestrictedFormGate(viewer, WRITES));
        }
    }
}
