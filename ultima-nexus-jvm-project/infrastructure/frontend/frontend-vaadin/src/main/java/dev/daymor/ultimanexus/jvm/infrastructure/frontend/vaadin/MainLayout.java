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

import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.Layout;
import com.vaadin.flow.server.menu.MenuConfiguration;

/**
 * The generated app's navigation shell — a Vaadin {@code AppLayout} with a side
 * navigation built from the registered routes.
 *
 * <p>
 * Registered as the application-wide {@link Layout}, every generated
 * {@code @Route} view nests inside it, so the app has a consistent frame with no
 * per-entity layout generation. The side navigation is populated from Vaadin's
 * {@link MenuConfiguration}, which collects the routes the generator exposes as
 * menu entries — a new entity's list view appears in the drawer automatically.
 * </p>
 *
 * {@snippet :
 * // Applied automatically to every @Route view; no user code required.
 * @Route("blog-posts")
 * public class BlogPostListView extends AbstractEntityListView<BlogPostResponse, UUID> {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Layout
public final class MainLayout extends AppLayout {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /**
     * Builds the navigation shell with a drawer toggle, a title, and a
     * route-derived side navigation.
     */
    public MainLayout() {

        super();
        final DrawerToggle toggle = new DrawerToggle();
        final H1 title = new H1("Ultima Nexus");
        title.getStyle().set("font-size", "var(--lumo-font-size-l)").set("margin", "0");
        addToNavbar(toggle, title);
        addToDrawer(new Scroller(buildSideNav()));
        setPrimarySection(Section.DRAWER);
    }

    private static SideNav buildSideNav() {

        final SideNav nav = new SideNav();
        MenuConfiguration.getMenuEntries().forEach(entry -> nav.addItem(new SideNavItem(entry.title(), entry.path())));
        return nav;
    }
}
