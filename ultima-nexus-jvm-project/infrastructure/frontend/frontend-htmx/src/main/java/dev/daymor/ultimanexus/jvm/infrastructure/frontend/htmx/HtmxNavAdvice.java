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

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Supplies the registered htmx navigation entries to every rendered view, so the
 * shared layout draws the same navigation bar on each generated page.
 *
 * <p>
 * Scoped to {@link org.springframework.stereotype.Controller}-annotated beans — the generated
 * {@code {Entity}HtmxController}s and index — it adds the collected
 * {@link HtmxNavRegistry} entries under {@code unNav} to each model, keeping the
 * generated controllers free of any menu-passing boilerplate. The layout reads
 * {@code ${unNav}} to render the links; a view that ignores the attribute is
 * unaffected.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; the shared layout iterates ${unNav}.
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxNavRegistry
 * @since  0.9.0
 */
@ControllerAdvice(annotations = HtmxView.class)
public class HtmxNavAdvice {

    /** The registry the entries are read from. */
    private final HtmxNavRegistry navRegistry;

    /**
     * Builds the advice over the shared navigation registry.
     *
     * @param navRegistry the registry the generated views populate at startup
     */
    public HtmxNavAdvice(final HtmxNavRegistry navRegistry) {

        this.navRegistry = navRegistry;
    }

    /**
     * Exposes the navigation entries to every controller's model.
     *
     * @return the registered navigation entries, ordered by title
     */
    @ModelAttribute("unNav")
    public List<HtmxNavEntry> navEntries() {

        return navRegistry.entries();
    }
}
