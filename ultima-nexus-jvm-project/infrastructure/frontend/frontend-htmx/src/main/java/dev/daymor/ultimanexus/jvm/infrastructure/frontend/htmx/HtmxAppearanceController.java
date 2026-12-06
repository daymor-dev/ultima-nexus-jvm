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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;

/**
 * Records a person's appearance choice and asks the browser to redraw the page.
 *
 * <p>
 * A {@code POST} because it changes stored state, which also means the application's
 * CSRF protection covers it — a {@code GET} that wrote a cookie would be triggerable
 * from any other site and would be cached.
 * </p>
 *
 * <p>
 * The response asks htmx to reload rather than swapping a fragment, because the
 * appearance lives on the document element and in the {@code color-scheme} meta tag
 * — neither of which a fragment swap can reach. A reload is also what makes the new
 * appearance apply to the browser's own furniture: the scrollbars and native form
 * controls are drawn by the browser, not by the page.
 * </p>
 *
 * {@snippet :
 *
 * // An input in the shared layout posts here:
 * // hx-post="/ultima-nexus-frontend/appearance?appearance=dark"
 * }
 *
 * @author Malcolm Rozé
 * @see    CookieAppearanceSource
 * @since  0.9.0
 */
@RestController
public class HtmxAppearanceController {

    /** The path a choice is posted to. */
    public static final String APPEARANCE_PATH = "/ultima-nexus-frontend/appearance";

    /** The header htmx reads to reload the page. */
    private static final String REFRESH_HEADER = "HX-Refresh";

    /**
     * Stores the chosen appearance and asks htmx to redraw the page.
     *
     * <p>
     * An unrecognised value stores {@link UiAppearance#SYSTEM} rather than failing:
     * the worst outcome of a bad value is following the device, which is the default
     * anyway, and answering an error would leave the page showing a choice that was
     * never recorded.
     * </p>
     *
     * @param  appearance the chosen token
     * @param  request    the current request, read for whether it was secure
     * @param  response   the response the cookie is set on
     * @return            an empty response instructing htmx to reload
     */
    @PostMapping(APPEARANCE_PATH)
    public ResponseEntity<Void> chooseAppearance(
        @RequestParam(name = "appearance", required = false) final String appearance, final HttpServletRequest request,
        final HttpServletResponse response) {

        CookieAppearanceSource.store(request, response, UiAppearance.of(appearance));

        return ResponseEntity.noContent().header(REFRESH_HEADER, "true").build();
    }
}
