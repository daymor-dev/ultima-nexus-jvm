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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.Serial;
import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;

/**
 * Emits the Vaadin view for a {@code @GeneratePage} declared page over the
 * reusable {@code AbstractContentView} base.
 *
 * <p>
 * A declared page is not derived from a single entity: it renders ordered
 * content blocks (a landing or content page), embeds the list views of one or
 * more entities (a dashboard), or both. This generator turns the neutral
 * {@link PageDirective} into a thin {@code {Page}View} subclass whose constructor
 * hands the base its blocks and its embedded list views; the base owns every
 * component mapping so the generated code stays declarative.
 * </p>
 *
 * <p>
 * The htmx renderer has no component model, so it composes the same page from
 * data: the generated controller injects each embedded entity's accessor and
 * renders every section's rows in one response, rather than emitting a page that
 * fetches its sections one by one once the browser has loaded it.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> sink = new ArrayList<>();
 * new PageGenerator(directive, "pkg.HomePage", "proc.Name", embeds).appendTo(sink);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PageGenerator {

    /** Route-prefix under which htmx page controllers mount, mirroring the entity path. */
    private static final String UI_PREFIX = "/ui/";

    /** Subpackage the generated page glue is emitted into. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** Suffix of the generated Vaadin page-view class. */
    private static final String VIEW_SUFFIX = "View";

    /** Suffix of the generated htmx page-controller class. */
    private static final String HTMX_CONTROLLER_SUFFIX = "HtmxController";

    /** {@code @Generated} / annotation value member name. */
    private static final String VALUE = "value";

    /** {@code $T.of(} immutable-list open template. */
    private static final String LIST_OPEN = "$T.of(";

    /** {@code $T.of()} empty-immutable-list template. */
    private static final String EMPTY_LIST = "$T.of()";

    /** The declaring package of the page marker type. */
    private final String packageName;

    /** The simple name of the page marker type. */
    private final String simpleName;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The neutral page directive driving route, title, content, and embeds. */
    private final PageDirective directive;

    /** The resolved embedded entities' list-view and accessor types, in order. */
    private final List<EmbeddedEntity> embeds;

    /**
     * Creates a page generator.
     *
     * @param packageName   the declaring package of the page marker type
     * @param simpleName    the simple name of the page marker type
     * @param processorName the originating processor name
     * @param directive     the neutral page directive
     * @param embeds        the resolved embedded entities (empty for a pure
     *                      content page)
     */
    public PageGenerator(
        final String packageName, final String simpleName, final String processorName, final PageDirective directive,
        final List<EmbeddedEntity> embeds) {

        this.packageName = packageName;
        this.simpleName = simpleName;
        this.processorName = processorName;
        this.directive = directive;
        this.embeds = List.copyOf(embeds);
    }

    /**
     * Appends the generated page views for every requested backend, for both a
     * content page and a multi-entity dashboard.
     *
     * @param sink the collector receiving the generated files
     */
    public void appendTo(final List<JavaFile> sink) {

        if (directive.emitsFor(FrontendViewModel.VAADIN)) {

            sink.add(vaadinView());
        }

        if (directive.emitsFor(FrontendViewModel.HTMX)) {

            sink.add(htmxController());
        }
    }

    private JavaFile vaadinView() {

        final TypeSpec type = TypeSpec.classBuilder(simpleName + VIEW_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.VAADIN_ROUTE)
                .addMember(VALUE, "$S", directive.route())
                .build())
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.VAADIN_PAGE_TITLE)
                .addMember(VALUE, "$S", directive.title())
                .build())
            .superclass(FrontendClassNames.ABSTRACT_CONTENT_VIEW)
            .addField(serialVersionUid())
            .addMethod(constructor())
            .build();
        return file(type);
    }

    private FieldSpec serialVersionUid() {

        return FieldSpec.builder(TypeName.LONG, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addAnnotation(Serial.class)
            .initializer("1L")
            .build();
    }

    private JavaFile htmxController() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName + HTMX_CONTROLLER_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", UI_PREFIX + normalizedRoute())
                .build());
        new PageHtmxControllerGenerator(directive, embeds).appendTo(type);
        return file(type.build());
    }

    private String normalizedRoute() {

        final String route = directive.route();

        if (route.startsWith("/")) {

            return route.substring(1);
        }
        return route;
    }

    private JavaFile file(final TypeSpec type) {

        return JavaFile.builder(packageName + FRONTEND_SUBPACKAGE, type)
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor() {

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final EmbeddedEntity embed: embeds) {

            builder.addParameter(embed.accessorType(), embed.accessorParam(), Modifier.FINAL);
        }
        return builder.addStatement("super($L, $L)", blocksArgument(), embeddedArgument()).build();
    }

    private CodeBlock blocksArgument() {

        if (directive.blocks().isEmpty()) {

            return CodeBlock.of(EMPTY_LIST, FrontendClassNames.LIST);
        }
        final CodeBlock.Builder blocks = CodeBlock.builder().add(LIST_OPEN, FrontendClassNames.LIST);
        boolean first = true;

        for (final PageDirective.Block block: directive.blocks()) {

            if (!first) {

                blocks.add(", ");
            }
            blocks.add("new $T($T.$L, $S)", FrontendClassNames.CONTENT_BLOCK, FrontendClassNames.CONTENT_BLOCK_KIND,
                block.kind(), block.text());
            first = false;
        }
        return blocks.add(")").build();
    }

    private CodeBlock embeddedArgument() {

        if (embeds.isEmpty()) {

            return CodeBlock.of("$T.<$T>of()", FrontendClassNames.LIST, FrontendClassNames.VAADIN_COMPONENT_TYPE);
        }
        final CodeBlock.Builder embedded = CodeBlock.builder().add(LIST_OPEN, FrontendClassNames.LIST);
        boolean first = true;

        for (final EmbeddedEntity embed: embeds) {

            if (!first) {

                embedded.add(", ");
            }
            embedded.add("new $T($L)", embed.listViewType(), embed.accessorParam());
            first = false;
        }
        return embedded.add(")").build();
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    /**
     * The resolved generated types of an entity embedded in a dashboard page — its
     * {@code {Entity}ListView} and the {@code {Entity}FrontendDataAccessor} the
     * view is constructed with.
     *
     * <p>
     * The htmx renderer has no component model, so it composes the dashboard from
     * data rather than from views: it needs the entity's own list route to link
     * through to, its model type, and its display columns. Those are resolved from
     * the same view model that drives the entity's own controller, so a column
     * added there appears on every dashboard embedding it.
     * </p>
     *
     * @param  listViewType  the generated Vaadin list-view type
     * @param  accessorType  the generated data-accessor type injected into the page
     * @param  accessorParam the constructor parameter name for the accessor
     * @param  title         the section heading, the entity's menu title
     * @param  uiBasePath    the entity's htmx list route
     * @param  modelType     the entity model type the columns read from
     * @param  columns       the display columns as (header, accessor-method) pairs
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record EmbeddedEntity(
        ClassName listViewType, ClassName accessorType, String accessorParam, String title, String uiBasePath,
        ClassName modelType, List<Column> columns) {

        /**
         * Canonical constructor defensively copying the columns while preserving
         * their declaration order.
         *
         * @param listViewType  the generated Vaadin list-view type
         * @param accessorType  the generated data-accessor type
         * @param accessorParam the constructor parameter name for the accessor
         * @param title         the section heading
         * @param uiBasePath    the entity's htmx list route
         * @param modelType     the entity model type
         * @param columns       the display columns
         */
        public EmbeddedEntity {

            columns = List.copyOf(columns);
        }

        /**
         * One display column of an embedded entity — the header the dashboard
         * renders and the model method the value is read through.
         *
         * <p>
         * The field's own name travels beside the header because only the name is
         * stable enough to key a translation on: the header is derived wording that
         * a translation replaces.
         * </p>
         *
         * @param  name     the field's own name, which its translation is keyed on
         * @param  header   the column header label
         * @param  accessor the model's value-accessor method name
         * @author          Malcolm Rozé
         * @since           0.9.0
         */
        public record Column(String name, String header, String accessor) {}
    }
}
