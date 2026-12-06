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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.Optional;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@link ClassName} of the generated {@code {Entity}Entity} class
 * for a language-neutral type.
 *
 * <p>
 * The generated name composes a package and a suffix, and each is configurable
 * independently. An explicit {@code @EntityConfig(packageName)} always wins;
 * otherwise a {@code SINGLE}-mode DTO type relocates its entity into the
 * {@code @DtoNaming(entityPackage)} sub-package, and every other case emits into
 * the source type's own package.
 * </p>
 *
 * {@snippet :
 *
 * ClassName targetEntity = SourceEntityTypeNameResolver.resolve(targetType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceEntityTypeNameResolver {

    /** The default suffix for generated entity class names. */
    private static final String DEFAULT_ENTITY_SUFFIX = "Entity";

    /** The FQN of the {@code @GenerateStack} annotation. */
    private static final String STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The FQN of the {@code @GenerateApplication} annotation. */
    private static final String APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** The FQN of the {@code @GenerateDto} annotation. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The FQN of the {@code @DtoNaming} annotation. */
    private static final String DTO_NAMING_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoNaming";

    /** The attribute holding a type's own {@code @EntityConfig}. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The attribute holding an application's {@code @EntityConfig} defaults. */
    private static final String APPLICATION_DEFAULTS_ATTR = "defaults";

    /** The DTO mode that relocates the entity into a sub-package. */
    private static final String SINGLE_MODE = "SINGLE";

    /** The default entity sub-package used by {@code SINGLE} mode. */
    private static final String DEFAULT_ENTITY_SUB_PACKAGE = "persistence";

    /** The {@code @DtoNaming} attribute naming the entity sub-package. */
    private static final String ENTITY_PACKAGE_ATTR = "entityPackage";

    private SourceEntityTypeNameResolver() {

        // Not instantiable
    }

    /**
     * Resolves the generated entity {@link ClassName} for the given type.
     *
     * @param  type the source type the entity is generated from
     * @return      the generated entity's class name
     */
    public static ClassName resolve(final SourceType type) {

        final ResolvedConfig config = entityConfig(type);
        final String suffix;

        if (config.entitySuffix().isEmpty()) {

            suffix = DEFAULT_ENTITY_SUFFIX;
        } else {

            suffix = config.entitySuffix();
        }
        final ClassName source = type.className();

        return ClassName.get(resolvePackage(type, config.packageName(), source.packageName()),
            source.simpleName() + suffix);
    }

    private static ResolvedConfig entityConfig(final SourceType type) {

        if (!SourceTriggerBundles.carries(type, STACK_FQN)) {

            final Optional<SourceType> application
                = type.enclosingType().filter(enclosing -> SourceTriggerBundles.carries(enclosing, APPLICATION_FQN));

            if (application.isPresent()) {

                return SourceEntityConfigReader.read(application.get(), APPLICATION_FQN, APPLICATION_DEFAULTS_ATTR);
            }
        }
        return SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_CONFIG_ATTR);
    }

    private static
        String resolvePackage(final SourceType type, final String explicitPackage, final String defaultPackage) {

        if (!explicitPackage.isEmpty()) {

            return explicitPackage;
        }
        final String subPackage;

        if (SINGLE_MODE.equals(dtoMode(type))) {

            subPackage = entitySubPackage(type);
        } else {

            subPackage = "";
        }

        if (subPackage.isEmpty()) {

            return defaultPackage;
        }
        return defaultPackage + '.' + subPackage;
    }

    /**
     * Resolves the generated Domain-to-Entity mapper of the given type,
     * or {@code null} when it generates none.
     *
     * <p>
     * A type whose domain model is its entity has nothing for a mapper
     * to convert between, and none is emitted. Which types those are is
     * decided by the DTO typology rather than by the two class names,
     * which differ even then — so the answer is resolved through the
     * same factory the rest of the generator uses instead of being
     * re-derived from the annotations here.
     * </p>
     *
     * @param  type the source type.
     * @return      the mapper class name, or {@code null} when the type
     *              generates no mapper.
     */
    public static @Nullable ClassName resolveEntityMapper(final SourceType type) {

        if (!generatesDto(type)) {

            return null;
        }
        final ClassName source = type.className();
        return DtoTypologyFactory.forSource(type, source.packageName(), source.simpleName()).entityMapperType();
    }

    /**
     * Resolves the domain model of the given type — the class its own entity
     * mapper maps to — or {@code null} when its entity is its domain model.
     *
     * <p>
     * A plain record gets a generated {@code {Source}Model}, a separate
     * class rather than a subtype, so a relationship pointing at it has to
     * name that class to hold what the related type's mapper produces.
     * </p>
     *
     * @param  type the source type.
     * @return      the domain model class name, or {@code null}.
     */
    public static @Nullable ClassName resolveDomainType(final SourceType type) {

        if (resolveEntityMapper(type) == null) {

            return null;
        }
        final ClassName source = type.className();
        return DtoTypologyFactory.forSource(type, source.packageName(), source.simpleName()).domainTypeOr(source);
    }

    /**
     * Returns whether the type is an entity declared inside a {@code @GenerateApplication} declaration, whose entity
     * is therefore its own domain model.
     *
     * <p>
     * The application front end emits the entity, its output port, adapter and controller on the entity itself and
     * writes no DTO layer, whatever annotation the inner type carries. The owner's own typology, the relationships
     * that point at it and every generator naming its model, request or mappers ask here, so they all agree on one
     * topology.
     * </p>
     *
     * {@snippet :
     *
     * DtoTypology typology = SourceEntityTypeNameResolver.entityIsDomainModel(type) ? DtoTypology.SAME : built;
     * }
     *
     * @param  type the source type.
     * @return      whether the type's entity is its domain model by virtue of being declared in an application.
     */
    public static boolean entityIsDomainModel(final SourceType type) {

        return type.enclosingType()
            .filter(enclosing -> SourceTriggerBundles.carries(enclosing, APPLICATION_FQN))
            .isPresent();
    }

    /**
     * Returns whether the type generates a DTO layer, and therefore a domain model distinct from its entity.
     *
     * <p>
     * An entity declared inside a {@code @GenerateApplication} declaration generates none: the application front end
     * keeps the entity as its domain model. Any other type generates one when it carries a generation trigger or
     * names {@code @GenerateDto}.
     * </p>
     *
     * @param  type the source type.
     * @return      whether a DTO layer is generated.
     */
    private static boolean generatesDto(final SourceType type) {

        return !entityIsDomainModel(type)
            && (SourceTriggerBundles.carries(type, STACK_FQN) || type.annotation(GENERATE_DTO_FQN).isPresent());
    }

    private static String dtoMode(final SourceType type) {

        return type.annotation(GENERATE_DTO_FQN).flatMap(dto -> dto.enumValue("mode")).orElse("");
    }

    private static String entitySubPackage(final SourceType type) {

        return type.annotation(DTO_NAMING_FQN)
            .filter(naming -> naming.hasAttribute(ENTITY_PACKAGE_ATTR))
            .flatMap(naming -> naming.stringValue(ENTITY_PACKAGE_ATTR))
            .orElse(DEFAULT_ENTITY_SUB_PACKAGE);
    }
}
