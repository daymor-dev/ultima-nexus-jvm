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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceFrontendDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ReadBinding;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityPackageReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the entities a {@code @GeneratePage} dashboard embeds into the
 * descriptors its generator renders from.
 *
 * <p>
 * An embedded entity contributes the generated view and accessor the dashboard
 * mounts, the route it links to, and the columns its table shows — all derived
 * from the entity's own declaration rather than from the page's. Keeping that
 * derivation here leaves the processing step responsible only for driving the
 * round.
 * </p>
 *
 * {@snippet :
 *
 * List<PageGenerator.EmbeddedEntity> embeds
 *     = PageEmbeddedEntityResolver.resolveEmbeds(pageAnnotation, environment, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PageEmbeddedEntityResolver {

    /** The {@code @GenerateStack} annotation FQN. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The {@code entity} attribute carrying the generated entity's config. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The frontend sub-package the generated views live in. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The {@code @GenerateFrontend} annotation FQN. */
    private static final String FRONTEND_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend";

    /** The framework's identity interface. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identifier field name. */
    private static final String ID_FIELD = "id";

    /** Annotation packages that never describe a persisted column. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", "dev.daymor.ultimanexus.jvm.annotation");

    private PageEmbeddedEntityResolver() {

        // Not instantiable
    }

    static List<PageGenerator.EmbeddedEntity> resolveEmbeds(
        final SourceAnnotation annotation, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        final List<PageGenerator.EmbeddedEntity> embeds = new ArrayList<>();

        for (final SourceType entity: EmbeddedEntityResolver.resolve(annotation, environment)) {

            embeds.add(toEmbed(entity, extensions));
        }
        return embeds;
    }

    private static
        PageGenerator.EmbeddedEntity toEmbed(final SourceType entity, final EntityGenerationExtensions extensions) {

        final ResolvedConfig config = SourceEntityConfigReader.read(entity, STACK_ANNOTATION, ENTITY_CONFIG_ATTR);
        final String defaultPackage = entity.packageName();
        final String resolvedPackage = SourceEntityPackageReader.read(entity, config.packageName(), defaultPackage);
        final String frontendPackage = resolvedPackage + FRONTEND_SUBPACKAGE;
        final String entityName = entity.simpleName();
        final ClassName listView = ClassName.get(frontendPackage, entityName + "ListView");
        final ClassName accessor = ClassName.get(frontendPackage, entityName + "FrontendDataAccessor");
        final String accessorParam = Character.toLowerCase(entityName.charAt(0)) + entityName.substring(1) + "Accessor";
        final FrontendDirective directive = frontendDirectiveOf(entity);
        final String route = FrontendViewModel.routeOf(entityName, directive);
        return new PageGenerator.EmbeddedEntity(listView, accessor, accessorParam, FrontendViewModel.menuTitleOf(route),
            "/" + FrontendViewModel.UI_PREFIX + "/" + route, modelTypeOf(entity, defaultPackage, entityName, directive),
            columnsOf(entity, extensions));
    }

    /**
     * Resolves the model type the embedded entity's columns read from — the same
     * type its own generated data accessor is parameterised with.
     *
     * <p>
     * This mirrors the entity's frontend binding: a client-bound view renders the
     * response DTO the typed client returns, a service-bound one renders the
     * application-layer domain type. Deriving it from a name convention instead
     * would disagree with the accessor as soon as the entity declares a DTO shape.
     * </p>
     *
     * @param  entity        the embedded entity's source type
     * @param  sourcePackage the entity's declaring package
     * @param  entityName    the entity's simple name
     * @param  directive     the entity's frontend directive, or {@code null} when
     *                       it declares none
     * @return               the model type the columns read values from
     */
    private static ClassName modelTypeOf(
        final SourceType entity, final String sourcePackage, final String entityName,
        final @Nullable FrontendDirective directive) {

        return DtoTypologyFactory.readTypeOf(entity, sourcePackage, entityName,
            ReadBinding.of(directive != null && directive.isClientBound()));
    }

    private static @Nullable FrontendDirective frontendDirectiveOf(final SourceType entity) {

        return entity.annotation(FRONTEND_ANNOTATION).map(SourceFrontendDirectiveReader::read).orElse(null);
    }

    private static List<PageGenerator.EmbeddedEntity.Column> columnsOf(
        final SourceType entity, final EntityGenerationExtensions extensions) {

        final List<PageGenerator.EmbeddedEntity.Column> columns = new ArrayList<>();

        for (final PropertyDescriptor property: SourcePropertyReader.read(entity, IDENTIFIABLE_FQN, Set.of(ID_FIELD),
            EXCLUDED_PACKAGES, extensions)) {

            if (!property.isRelationship() && !property.isEmbeddable() && !property.isAutoEmbeddable()) {

                columns.add(new PageGenerator.EmbeddedEntity.Column(property.fieldName(),
                    FrontendViewModel.labelOf(property.fieldName()), accessorOf(property)));
            }
        }
        return columns;
    }

    private static String accessorOf(final PropertyDescriptor property) {

        return GetterNames.toGetterName(property.fieldName(), property.type());
    }
}
