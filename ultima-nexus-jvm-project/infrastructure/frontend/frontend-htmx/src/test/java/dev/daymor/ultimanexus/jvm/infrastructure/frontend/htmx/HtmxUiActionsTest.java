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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HtmxUiActions}, verifying that every neutral action
 * kind resolves to a control shape and target the list fragment can render.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxUiActionsTest {

    /** The entity route base used across the fixtures. */
    private static final String BASE = "/products";

    /** The export route used across the download fixtures. */
    private static final String EXPORT_ROUTE = "export.csv";

    /** An absolute route used by the pass-through fixture. */
    private static final String ABSOLUTE_ROUTE = "/elsewhere";

    /** The label used by the export fixtures. */
    private static final String EXPORT_LABEL = "Export";

    private static Map<String, Object> resolve(final UiActionKind kind, final String route, final boolean confirm) {

        return HtmxUiActions.resolve(new UiAction("Go", kind, route, "op", confirm), BASE, null);
    }

    @Test
    void shouldResolveEveryKindToSomeControlShape() {

        for (final UiActionKind kind: UiActionKind.values()) {

            final Map<String, Object> model = resolve(kind, null, false);

            assertThat(model.get(HtmxUiActions.CONTROL_KEY)).as("kind %s must resolve to a control", kind)
                .isIn(HtmxUiActions.CONTROL_LINK, HtmxUiActions.CONTROL_DOWNLOAD, HtmxUiActions.CONTROL_REQUEST);
        }
    }

    @Test
    void shouldRenderNavigationKindsAsLinks() {

        assertThat(resolve(UiActionKind.CREATE, null, false)).containsEntry(HtmxUiActions.CONTROL_KEY,
            HtmxUiActions.CONTROL_LINK);
        assertThat(resolve(UiActionKind.EDIT, null, false)).containsEntry(HtmxUiActions.CONTROL_KEY,
            HtmxUiActions.CONTROL_LINK);
        assertThat(resolve(UiActionKind.NAVIGATE, null, false)).containsEntry(HtmxUiActions.CONTROL_KEY,
            HtmxUiActions.CONTROL_LINK);
        assertThat(resolve(UiActionKind.CANCEL, null, false)).containsEntry(HtmxUiActions.CONTROL_KEY,
            HtmxUiActions.CONTROL_LINK);
    }

    @Test
    void shouldRenderExportAsDownload() {

        final Map<String, Object> model = resolve(UiActionKind.EXPORT, EXPORT_ROUTE, false);

        assertThat(model).containsEntry(HtmxUiActions.CONTROL_KEY, HtmxUiActions.CONTROL_DOWNLOAD)
            .containsEntry(HtmxUiActions.HREF_KEY, BASE + '/' + EXPORT_ROUTE);
    }

    @Test
    void shouldIssueDeleteVerbForDeleteAction() {

        final Map<String, Object> model = resolve(UiActionKind.DELETE, null, false);

        assertThat(model).containsEntry(HtmxUiActions.CONTROL_KEY, HtmxUiActions.CONTROL_REQUEST)
            .containsEntry(HtmxUiActions.VERB_KEY, "delete");
    }

    @Test
    void shouldIssuePostVerbForSubmitAction() {

        final Map<String, Object> model = resolve(UiActionKind.SUBMIT, null, false);

        assertThat(model).containsEntry(HtmxUiActions.VERB_KEY, "post");
    }

    @Test
    void shouldCarryConfirmationPromptOnlyWhenRequested() {

        assertThat(resolve(UiActionKind.DELETE, null, true)).containsKey(HtmxUiActions.CONFIRM_KEY);
        assertThat(resolve(UiActionKind.DELETE, null, false)).doesNotContainKey(HtmxUiActions.CONFIRM_KEY);
    }

    @Test
    void shouldKeepAnAbsoluteRouteUnchanged() {

        assertThat(resolve(UiActionKind.NAVIGATE, ABSOLUTE_ROUTE, false)).containsEntry(HtmxUiActions.HREF_KEY,
            ABSOLUTE_ROUTE);
    }

    @Test
    void shouldAppendTheRowIdForRowScopedAction() {

        final Map<String, Object> model
            = HtmxUiActions.resolve(new UiAction("Delete", UiActionKind.DELETE, null, "deleteById", false), BASE, "42");

        assertThat(model).containsEntry(HtmxUiActions.HREF_KEY, "/products/42");
    }

    @Test
    void shouldResolveEveryActionInDeclarationOrder() {

        final List<Map<String, Object>> resolved
            = HtmxUiActions.resolveAll(List.of(new UiAction("New", UiActionKind.CREATE, "form", null, false),
                new UiAction(EXPORT_LABEL, UiActionKind.EXPORT, EXPORT_ROUTE, null, false)), BASE, null);

        assertThat(resolved).extracting(model -> model.get(HtmxUiActions.LABEL_KEY))
            .containsExactly("New", EXPORT_LABEL);
    }
}
