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

import java.util.List;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/**
 * The reusable Vaadin content view a generated {@code {Page}View} extends — the
 * page-declared, not entity-derived, rendering path.
 *
 * <p>
 * This base renders a declared page: an ordered list of {@link ContentBlock
 * content blocks} (headings, paragraphs, raw HTML) followed by any embedded
 * components (the entity list views a dashboard composes). A pure landing or
 * content page supplies only blocks; a dashboard supplies embedded grids; a page
 * may supply both. The generated subclass passes its blocks and embedded views
 * through {@code super(...)}, so the base owns every component mapping and the
 * generated code stays declarative.
 * </p>
 *
 * {@snippet :
 * @Route("")
 * @PageTitle("Home")
 * public class HomePageView extends AbstractContentView {
 *
 *     public HomePageView() {
 *
 *         super(List.of(new ContentBlock(ContentBlock.Kind.HEADING, "Welcome"),
 *             new ContentBlock(ContentBlock.Kind.PARAGRAPH, "Build any app.")), List.of());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public abstract class AbstractContentView extends VerticalLayout {

    /** The stable DOM id of the content region wrapping the blocks. */
    public static final String CONTENT_ID = "un-page-content";

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** The static content blocks rendered on the page, in order. */
    private final List<ContentBlock> blocks;

    /**
     * Builds the content view from its blocks and embedded components.
     *
     * @param contentBlocks the ordered static content blocks
     * @param embedded      the embedded components (entity list views for a
     *                      dashboard)
     */
    @SuppressWarnings({
        "this-escape", "PMD.ConstructorCallsOverridableMethod"
    })
    @SuppressFBWarnings(
        value = "CT_CONSTRUCTOR_THROW",
        justification = "The generated page glue always supplies non-null immutable lists, so the defensive copy "
            + "never throws; the view is a leaf class fully built before use.")
    protected AbstractContentView(final List<ContentBlock> contentBlocks, final List<Component> embedded) {

        super();
        this.blocks = List.copyOf(contentBlocks);
        setId(CONTENT_ID);

        for (final ContentBlock block: blocks) {

            add(render(block));
        }

        for (final Component component: List.copyOf(embedded)) {

            add(component);
        }
    }

    private static Component render(final ContentBlock block) {

        return switch (block.kind()) {

            case HEADING -> new H2(block.text());
            case PARAGRAPH -> new Paragraph(block.text());
            case HTML -> new Html(block.text());
        };
    }
}
