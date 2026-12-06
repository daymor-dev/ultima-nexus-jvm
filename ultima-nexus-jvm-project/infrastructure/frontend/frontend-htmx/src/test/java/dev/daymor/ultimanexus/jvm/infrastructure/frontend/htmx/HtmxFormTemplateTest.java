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

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shipped form template for an entity with a restricted, required
 * field, as the viewer allowed to write it and as one who is not.
 *
 * <p>
 * The template is rendered rather than read, because a Thymeleaf condition that
 * never matches is indistinguishable from a correct one in the source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxFormTemplateTest {

    /** The form's route base, relative so no servlet context is needed to resolve it. */
    private static final String BASE_PATH = "ui/payrolls";

    /** The form page. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String FORM_FRAGMENT = "form";

    /** The restricted field's input. */
    private static final String SALARY_INPUT = "name=\"salary\"";

    /** The unrestricted field's input. */
    private static final String NAME_INPUT = "name=\"employeeName\"";

    /** The save control. */
    private static final String SAVE_BUTTON = ">Save<";

    /** The notice a viewer who cannot create is shown. */
    private static final String BLOCKED_NOTICE = "You cannot create this record.";

    /** The restricted field. */
    private static final String SALARY = "salary";

    /** The role admitted to write it. */
    private static final String PAYROLL = "PAYROLL";

    /** A viewer holding no role the restricted field admits. */
    private static final UiViewer LISTENER = UiViewer.signedIn("joe", Set.of("LISTENER"));

    /** The entity's restricted fields. */
    private static final RestrictedFieldWrites WRITES
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)));

    @Test
    void shouldRenderTheRestrictedInputAsRequiredForViewerHoldingItsRole() {

        final String html = render(UiViewer.signedIn("jane", Set.of(PAYROLL)), WriteKind.CREATE);

        assertThat(html).contains(SALARY_INPUT)
            .contains("required=\"required\"")
            .contains(SAVE_BUTTON)
            .doesNotContain(BLOCKED_NOTICE);
    }

    @Test
    void shouldExplainAndOfferNoSaveToViewerWhoCanNeverCreate() {

        final String html = render(LISTENER, WriteKind.CREATE);

        assertThat(html).doesNotContain(SALARY_INPUT)
            .contains(NAME_INPUT)
            .contains(BLOCKED_NOTICE)
            .contains("<strong>Salary</strong>")
            .doesNotContain(SAVE_BUTTON);
    }

    @Test
    void shouldLetViewerWithoutTheRoleEditTheOtherFields() {

        final String html = render(LISTENER, WriteKind.REPLACE);

        assertThat(html).doesNotContain(SALARY_INPUT)
            .contains(NAME_INPUT)
            .contains(SAVE_BUTTON)
            .doesNotContain(BLOCKED_NOTICE);
    }

    private static String render(final UiViewer viewer, final WriteKind kind) {

        final Context context = new Context();
        context.setVariable("title", "Payrolls");
        context.setVariable("basePath", BASE_PATH);
        context.setVariable("action", BASE_PATH);
        context.setVariable("fields", List.of(input("employeeName", "Employee Name"), input(SALARY, "Salary")));
        context.setVariables(HtmxRestrictedWrites.formAttributes(WRITES, viewer, kind));

        return ShippedTemplates.engine().process(FORM_TEMPLATE, Set.of(FORM_FRAGMENT), context);
    }

    private static Map<String, Object> input(final String name, final String label) {

        return Map.of("name", name, "label", label, "editable", true, "value", "");
    }
}
