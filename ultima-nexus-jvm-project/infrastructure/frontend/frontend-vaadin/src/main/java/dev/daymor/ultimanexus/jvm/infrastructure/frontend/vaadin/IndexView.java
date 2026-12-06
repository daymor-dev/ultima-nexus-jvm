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

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.menu.MenuConfiguration;

/**
 * The default landing view a generated Vaadin app shows at its root path — a
 * heading and a list of links to every generated entity view.
 *
 * <p>
 * A generated app with several entity views but no hand-declared landing page
 * would otherwise have nothing at {@code "/"}. This view fills that gap: it reads
 * the same {@link MenuConfiguration} menu entries the navigation drawer draws
 * from, so it always lists exactly the generated views with no per-app code. The
 * generator registers it at the root path only when the application declares no
 * root route of its own, so a hand-written landing page transparently wins.
 * </p>
 *
 * {@snippet :
 * // Registered at "" by the generated index route registrar; no user code required.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Route(value = "", registerAtStartup = false)
public final class IndexView extends VerticalLayout {

    /** The stable DOM id of the index links region, for tests and styling. */
    public static final String LINKS_ID = "un-index-links";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Builds the landing view with a heading and a link per registered menu entry.
     */
    public IndexView() {

        super();
        add(new H2("Ultima Nexus"));
        final SideNav links = new SideNav();
        links.setId(LINKS_ID);
        MenuConfiguration.getMenuEntries()
            .forEach(entry -> links.addItem(new SideNavItem(entry.title(), entry.path())));
        add(links);
    }
}
