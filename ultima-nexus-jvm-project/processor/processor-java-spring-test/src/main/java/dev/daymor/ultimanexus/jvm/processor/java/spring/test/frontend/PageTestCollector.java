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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourcePageDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Collects the functional tests of a {@code @GeneratePage} declaration that
 * carries {@code @GenerateTests}.
 *
 * <p>
 * A page is not an entity: it has no CRUD surface, so none of the entity tiers
 * apply. The Vaadin render test is gated like an entity's render test, on the
 * {@code frontendRender} tier; the htmx page test drives the running server like
 * an entity's full-stack frontend test, on the {@code frontendFullstack} tier.
 * </p>
 *
 * <p>
 * Whether the application keeps a relational store is read from the round: a
 * dashboard embeds persisted entities, and any stack or application declared
 * alongside the page runs on a datasource the test context must be given. A
 * static page in an application with no persistence of its own is tested with
 * no database.
 * </p>
 *
 * {@snippet :
 *
 * if (PageTestCollector.isPage(type)) {
 *
 *     List<JavaFile> files = PageTestCollector.collect(type, config, processorName, roundTypes);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PageFunctionalTestEmitter
 * @since  0.9.0
 */
public final class PageTestCollector {

    /** The {@code @GeneratePage} annotation FQN. */
    private static final String PAGE_FQN = "dev.daymor.ultimanexus.jvm.annotation.GeneratePage";

    /** The declarations whose presence means the application runs on a relational store. */
    private static final Set<String> PERSISTING_DECLARATIONS = Set.of(
        "dev.daymor.ultimanexus.jvm.annotation.GenerateStack", "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity",
        "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication");

    private PageTestCollector() {

        // Not instantiable
    }

    /**
     * Returns whether the declaration is a {@code @GeneratePage}.
     *
     * {@snippet :
     *
     * boolean page = PageTestCollector.isPage(type);
     * }
     *
     * @param  type the declaration
     * @return      {@code true} when it carries {@code @GeneratePage}
     */
    public static boolean isPage(final SourceType type) {

        return type.hasAnnotation(PAGE_FQN);
    }

    /**
     * Collects the page's functional tests the configuration enables.
     *
     * {@snippet :
     *
     * List<JavaFile> files
     *     = PageTestCollector.collect(type, config, processorName, roundTypes, TenantResolverOption.HEADER);
     * }
     *
     * @param  pageType       the {@code @GeneratePage} declaration
     * @param  config         the resolved {@code @GenerateTests} configuration
     * @param  processorName  the {@code @Generated} value
     * @param  roundTypes     the declarations of the current round, read for
     *                        persistence and security
     * @param  tenantResolver how the application resolves a request's tenant
     * @return                the generated files, empty when no page test applies
     */
    public static List<JavaFile> collect(
        final SourceType pageType, final GenerateTestsConfig config, final String processorName,
        final List<? extends SourceType> roundTypes, final TenantResolverOption tenantResolver) {

        final Optional<SourceAnnotation> annotation = pageType.annotation(PAGE_FQN);

        if (annotation.isEmpty()) {

            return List.of();
        }
        final PageDirective directive = SourcePageDirectiveReader.read(annotation.get());
        final PageTestTarget page = new PageTestTarget(pageType.packageName(), pageType.simpleName(), directive,
            directive.isDashboard() || declaresPersistence(roundTypes));
        final List<JavaFile> files = new ArrayList<>();

        if (config.frontendRender()) {

            addIfNonNull(files, PageFunctionalTestEmitter.emitVaadinRender(page, processorName, config.profile()));
        }

        if (config.frontendFullstack()) {

            addIfNonNull(files, PageFunctionalTestEmitter.emitHtmx(page, processorName, config.profile(),
                SecurityRolesResolver.resolve(pageType, roundTypes, tenantResolver)));
        }
        return files;
    }

    // Entities are commonly nested records inside one application class, and the round carries only
    // root elements — so a search that does not descend sees none of them.
    private static boolean declaresPersistence(final List<? extends SourceType> types) {

        return types.stream()
            .anyMatch(type -> PERSISTING_DECLARATIONS.stream().anyMatch(type::hasAnnotation)
                || declaresPersistence(type.nestedTypes()));
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
