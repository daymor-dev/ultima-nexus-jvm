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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;

/**
 * Emits the htmx controller for a {@code @GeneratePage} declared page — the
 * hypermedia peer of the generated Vaadin page view.
 *
 * <p>
 * A content page renders its blocks alone. A dashboard additionally embeds one
 * or more entities: htmx has no component model to compose views with, so the
 * controller injects each embedded entity's data accessor and renders every
 * section's rows into the same response. Composing on the server rather than
 * emitting a page that fetches each section after loading keeps the dashboard
 * arriving whole instead of popping its sections in one at a time.
 * </p>
 *
 * <p>
 * A section's columns come from the same resolution that drives the entity's own
 * list view, so the dashboard and the list it links to cannot disagree.
 * </p>
 *
 * {@snippet :
 *
 * TypeSpec.Builder controller = TypeSpec.classBuilder("HomeHtmxController");
 * new PageHtmxControllerGenerator(directive, embeds).appendTo(controller);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageGenerator
 * @since  0.9.0
 */
final class PageHtmxControllerGenerator {

    /** {@code $T.of(} immutable-list open template. */
    private static final String LIST_OPEN = "$T.of(";

    /** {@code $T.of()} empty-immutable-list template. */
    private static final String EMPTY_LIST = "$T.of()";

    /** The Spring MVC model parameter name on a generated handler. */
    private static final String MODEL_PARAM = "model";

    /** The neutral page directive driving title, content, and embeds. */
    private final PageDirective directive;

    /** The resolved embedded entities, in declaration order. */
    private final List<PageGenerator.EmbeddedEntity> embeds;

    /**
     * Creates an htmx page-controller generator.
     *
     * @param directive the neutral page directive
     * @param embeds    the resolved embedded entities, empty for a content page
     */
    PageHtmxControllerGenerator(final PageDirective directive, final List<PageGenerator.EmbeddedEntity> embeds) {

        this.directive = directive;
        this.embeds = List.copyOf(embeds);
    }

    /**
     * Appends the controller's members to the given type builder, rendering a
     * dashboard when the page embeds entities and a content page otherwise.
     *
     * @param type the controller type builder to append to
     */
    void appendTo(final TypeSpec.Builder type) {

        if (directive.isDashboard()) {

            appendDashboard(type);
        } else {

            type.addMethod(contentMethod());
        }
    }

    private void appendDashboard(final TypeSpec.Builder type) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final PageGenerator.EmbeddedEntity embed: embeds) {

            type.addField(embed.accessorType(), embed.accessorParam(), Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(embed.accessorType(), embed.accessorParam(), Modifier.FINAL)
                .addStatement("this.$N = $N", embed.accessorParam(), embed.accessorParam());
        }
        type.addMethod(constructor.build()).addMethod(dashboardMethod());
    }

    private MethodSpec dashboardMethod() {

        return handler("dashboard")
            .addStatement("model.addAllAttributes($T.dashboardModel($S, $L, $L))",
                FrontendClassNames.HTMX_DASHBOARD_SUPPORT, directive.title(), blocksArgument(), sectionsArgument())
            .addStatement("return $T.DASHBOARD_VIEW", FrontendClassNames.HTMX_DASHBOARD_SUPPORT)
            .build();
    }

    private MethodSpec contentMethod() {

        return handler("content")
            .addStatement("model.addAllAttributes($T.contentModel($S, $L))", FrontendClassNames.HTMX_VIEW_SUPPORT,
                directive.title(), blocksArgument())
            .addStatement("return $T.CONTENT_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT)
            .build();
    }

    private static MethodSpec.Builder handler(final String name) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(FrontendClassNames.GET_MAPPING)
            .returns(String.class)
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL);
    }

    private CodeBlock sectionsArgument() {

        final CodeBlock.Builder sections = CodeBlock.builder().add(LIST_OPEN, FrontendClassNames.LIST);
        boolean first = true;

        for (final PageGenerator.EmbeddedEntity embed: embeds) {

            if (!first) {

                sections.add(", ");
            }
            sections.add("new $T<>($S, $S, $N, $L)", FrontendClassNames.HTMX_DASHBOARD_SECTION, embed.title(),
                embed.uiBasePath(), embed.accessorParam(), columnsArgument(embed));
            first = false;
        }
        return sections.add(")").build();
    }

    private static CodeBlock columnsArgument(final PageGenerator.EmbeddedEntity embed) {

        if (embed.columns().isEmpty()) {

            return CodeBlock.of(EMPTY_LIST, FrontendClassNames.LIST);
        }
        final CodeBlock.Builder columns = CodeBlock.builder().add(LIST_OPEN, FrontendClassNames.LIST);
        boolean first = true;

        for (final PageGenerator.EmbeddedEntity.Column column: embed.columns()) {

            if (!first) {

                columns.add(", ");
            }
            columns.add("new $T<>($S, $S, $T::$L)", FrontendClassNames.HTMX_COLUMN, column.name(), column.header(),
                embed.modelType(), column.accessor());
            first = false;
        }
        return columns.add(")").build();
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
            blocks.add("new $T($S, $S)", FrontendClassNames.HTMX_CONTENT_BLOCK, block.kind(), block.text());
            first = false;
        }
        return blocks.add(")").build();
    }
}
