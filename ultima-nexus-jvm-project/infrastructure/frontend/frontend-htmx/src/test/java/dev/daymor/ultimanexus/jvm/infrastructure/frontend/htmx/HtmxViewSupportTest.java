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

import dev.daymor.ultimanexus.jvm.application.contract.ui.DefaultTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the htmx view-model and theme support.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxViewSupportTest {

    /** Sample page title. */
    private static final String TITLE = "Blog posts";

    /** Sample route base. */
    private static final String BASE = "/blog-posts";

    /** Sample entity identifier. */
    private static final String ID = "id-1";

    /** Sample field name and column header. */
    private static final String TITLE_FIELD = "title";

    /** Sample column header label. */
    private static final String TITLE_HEADER = "Title";

    /** Sample field value. */
    private static final String VALUE = "First";

    /** The base-path model key. */
    private static final String BASE_PATH = "basePath";

    /** The form-action model key. */
    private static final String ACTION = "action";

    /** The form-fields model key. */
    private static final String FIELDS = "fields";

    /** The dashboard-sections model key. */
    private static final String SECTIONS = "sections";

    /** The column-headers model key. */
    private static final String HEADERS = "headers";

    /** The row key saying whether the viewer may write the row. */
    private static final String WRITABLE = "writable";

    /** The table-rows model key. */
    private static final String ROWS = "rows";

    @Test
    void shouldBuildListModelRowsFromColumnsAndData() {

        final FrontendDataAccessor<Post, String> accessor = new StubAccessor(List.of(new Post(ID, VALUE)));
        final List<HtmxColumn<Post>> columns = List.of(new HtmxColumn<>(TITLE_FIELD, TITLE_HEADER, Post::title));

        final Map<String, Object> model = HtmxViewSupport.listModel(TITLE, BASE, accessor, columns);

        assertThat(model).containsEntry(TITLE_FIELD, TITLE).containsEntry(BASE_PATH, BASE);
        assertThat(model.get(HEADERS)).isEqualTo(List.of(TITLE_HEADER));
        assertThat((List<?>) model.get(ROWS)).hasSize(1);
    }

    @Test
    void shouldMarkEachRowWithWhetherTheViewerMayWriteIt() {

        final FrontendDataAccessor<Post, String> accessor
            = new StubAccessor(List.of(new Post(ID, VALUE), new Post("id-2", "Second")));
        final List<HtmxColumn<Post>> columns = List.of(new HtmxColumn<>(TITLE_FIELD, TITLE_HEADER, Post::title));

        final Map<String, Object> model
            = HtmxViewSupport.listModel(TITLE, BASE, accessor, columns, List.of(), "", post -> ID.equals(post.id()));

        assertThat(writableFlags(model)).containsExactly(true, false);
    }

    @Test
    void shouldMarkEveryRowWritableWhenNoRuleIsGiven() {

        final FrontendDataAccessor<Post, String> accessor = new StubAccessor(List.of(new Post(ID, VALUE)));
        final List<HtmxColumn<Post>> columns = List.of(new HtmxColumn<>(TITLE_FIELD, TITLE_HEADER, Post::title));

        final Map<String, Object> model = HtmxViewSupport.listModel(TITLE, BASE, accessor, columns);

        assertThat(writableFlags(model)).containsExactly(true);
    }

    @Test
    void shouldBuildCreateFormModelPostingToBasePath() {

        final List<HtmxField<Post>> fields = List.of(new HtmxField<>(TITLE_FIELD, TITLE_HEADER, true, Post::title));

        final Map<String, Object> model = HtmxViewSupport.formModel(TITLE, BASE, BASE, fields, null);

        assertThat(model).containsEntry(BASE_PATH, BASE).containsEntry(ACTION, BASE);
        assertThat((List<?>) model.get(FIELDS)).hasSize(1);
    }

    @Test
    void shouldBuildEditFormModelPopulatedFromExistingEntityPostingToIdentifiedPath() {

        final List<HtmxField<Post>> fields = List.of(new HtmxField<>(TITLE_FIELD, TITLE_HEADER, true, Post::title));
        final String editAction = BASE + "/" + ID;

        final Map<String, Object> model
            = HtmxViewSupport.formModel(TITLE, BASE, editAction, fields, new Post(ID, VALUE));

        assertThat(model).containsEntry(BASE_PATH, BASE).containsEntry(ACTION, editAction);

        final List<?> inputs = (List<?>) model.get(FIELDS);
        assertThat(inputs).hasSize(1);
        final Map<?, ?> firstInput = (Map<?, ?>) inputs.get(0);
        assertThat(firstInput.get("value")).isEqualTo(VALUE);
    }

    @Test
    void shouldRenderEverySectionRowWhenBuildingTheDashboardModel() {

        final HtmxDashboardSection<Post, String> section
            = new HtmxDashboardSection<>(TITLE_HEADER, BASE, new StubAccessor(List.of(new Post(ID, VALUE))),
                List.of(new HtmxColumn<>(TITLE_FIELD, TITLE_HEADER, Post::title)));

        final Map<String, Object> model = HtmxDashboardSupport.dashboardModel(TITLE, List.of(), List.of(section));

        final List<?> sections = (List<?>) model.get(SECTIONS);
        assertThat(sections).hasSize(1);
        final Map<?, ?> rendered = (Map<?, ?>) sections.get(0);

        // The rows are rendered into the model here rather than fetched by the browser afterwards, so the
        // whole dashboard arrives in one response instead of popping its sections in one at a time.
        assertThat(rendered.get(TITLE_FIELD)).isEqualTo(TITLE_HEADER);
        assertThat(rendered.get(BASE_PATH)).isEqualTo(BASE);
        assertThat(rendered.get(HEADERS)).isEqualTo(List.of(TITLE_HEADER));
        assertThat((List<?>) rendered.get(ROWS)).hasSize(1);
    }

    @Test
    void shouldKeepContentBlocksAlongsideSectionsWhenTheDashboardDeclaresBoth() {

        final HtmxDashboardSection<Post, String> section = new HtmxDashboardSection<>(TITLE_HEADER, BASE,
            new StubAccessor(List.of()), List.of(new HtmxColumn<>(TITLE_FIELD, TITLE_HEADER, Post::title)));

        final Map<String, Object> model = HtmxDashboardSupport.dashboardModel(TITLE,
            List.of(new HtmxContentBlock("HEADING", VALUE)), List.of(section));

        assertThat((List<?>) model.get("blocks")).hasSize(1);
        assertThat((List<?>) model.get(SECTIONS)).hasSize(1);
    }

    @Test
    void shouldMapThemeTokensToCssVariables() {

        final String css = HtmxThemeSupport.toCssVariables(DefaultTheme.get(), UiColorScheme.LIGHT);

        assertThat(css).contains(":root {").contains("color-scheme: light;").contains("--un-color-primary: #3b5bdb;");
    }

    @Test
    void shouldReturnNavEntriesOrderedByTitleAndDedupedByPath() {

        final String widgets = "Widgets";
        final String blogPath = "/ui/blog-posts";
        final String blogArticles = "Blog Articles";
        final HtmxNavRegistry registry = new HtmxNavRegistry();
        registry.register(widgets, "/ui/widgets");
        registry.register("Blog Posts", blogPath);
        registry.register(blogArticles, blogPath);

        assertThat(registry.entries()).extracting(HtmxNavEntry::title).containsExactly(blogArticles, widgets);
    }

    private static List<Object> writableFlags(final Map<String, Object> model) {

        return ((List<?>) model.get(ROWS)).stream().<Object>map(row -> ((Map<?, ?>) row).get(WRITABLE)).toList();
    }

    /**
     * Minimal entity used by the tests.
     *
     * @param id    the identifier
     * @param title the title
     */
    private record Post(String id, String title) {}

    /**
     * Fixed-data accessor for the tests.
     *
     * @param posts the fixed entity list returned by the accessor
     */
    private record StubAccessor(List<Post> posts) implements FrontendDataAccessor<Post, String> {

        @Override
        public List<Post> findAll() {

            return posts;
        }

        @Override
        public Post findById(final String id) {

            return posts.get(0);
        }

        @Override
        public void deleteById(final String id) {

            // no-op for the test stub
        }

        @Override
        public String idOf(final Post model) {

            return model.id();
        }
    }
}
