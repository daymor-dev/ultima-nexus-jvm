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

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOwnership;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HtmxOwnership}, rendered through the shipped form template.
 *
 * <p>
 * The template is rendered rather than the model inspected alone: a radio whose
 * {@code checked} condition never matches reads exactly like one that works.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxOwnershipTest {

    /** The form fragment under test. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String FORM_FRAGMENT = "form";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** The subject the viewers sign in as. */
    private static final String ALICE = "alice";

    /** An entity whose owner is the principal's name. */
    private static final UiOwnership OWNERSHIP = new UiOwnership(Set.of(ADMIN), true);

    /** A shared-role holder. */
    private static final UiViewer CURATOR = UiViewer.signedIn(ALICE, Set.of(ADMIN));

    /** The route base and submit target of the fixture form. */
    private static final String BASE_PATH = "ui/memos";

    /** The choice's legend. */
    private static final String LEGEND = "Shared with";

    /** The private choice, checked. */
    private static final String PRIVATE_CHECKED = "value=\"PRIVATE\" checked";

    /** The shared choice, checked. */
    private static final String EVERYONE_CHECKED = "value=\"EVERYONE\" checked";

    private static String render(final Map<String, Object> sharing) {

        final Context context = new Context();
        context.setVariable("title", "Memos");
        context.setVariable("basePath", BASE_PATH);
        context.setVariable("action", BASE_PATH);
        context.setVariable("fields", List.of(Map.of("name", "text", "label", "Text", "editable", true, "value", "")));
        context.setVariables(sharing);

        return ShippedTemplates.engine().process(FORM_TEMPLATE, Set.of(FORM_FRAGMENT), context);
    }

    @Test
    void shouldOfferNoChoiceToViewerWithoutSharedRole() {

        final String html = render(HtmxOwnership.newRowSharing(OWNERSHIP, UiViewer.signedIn(ALICE, Set.of("USER"))));

        assertThat(html).doesNotContain(LEGEND).doesNotContain("name=\"sharing\"");
    }

    @Test
    void shouldStartNewRowOnJustMe() {

        final String html = render(HtmxOwnership.newRowSharing(OWNERSHIP, CURATOR));

        assertThat(html).contains(LEGEND)
            .contains("Just me")
            .contains("Everyone")
            .contains(PRIVATE_CHECKED)
            .doesNotContain(EVERYONE_CHECKED);
    }

    @Test
    void shouldStartSharedRowOnEveryone() {

        final String html = render(HtmxOwnership.storedRowSharing(OWNERSHIP, CURATOR, null));

        assertThat(html).contains(EVERYONE_CHECKED).doesNotContain(PRIVATE_CHECKED);
    }

    @Test
    void shouldNeverRenderAnOwnerInput() {

        final String html = render(HtmxOwnership.storedRowSharing(OWNERSHIP, CURATOR, ALICE));

        assertThat(html).doesNotContain("name=\"owner\"");
    }
}
