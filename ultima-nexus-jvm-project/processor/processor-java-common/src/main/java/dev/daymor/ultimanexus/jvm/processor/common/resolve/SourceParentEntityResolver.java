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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the parent an entity inherits from into the link the generators
 * consume.
 *
 * <p>
 * A child entity declares its parent by name, so the parent has to be looked
 * up through the host compiler and read the same way the child was. Resolving
 * it here keeps the inherited columns, the inheritance strategy, and the
 * child-only property set identical whichever language the child was written
 * in.
 * </p>
 *
 * {@snippet :
 *
 * SourceParentEntityResolver.Resolution parent
 *     = SourceParentEntityResolver.resolve(config.parentFqn(), "Entity", properties, environment, extensions);
 *
 * ParentLink link = parent.toParentLink();
 * }
 *
 * @author Malcolm Rozé
 * @see    ParentLink
 * @since  0.9.0
 */
public final class SourceParentEntityResolver {

    /** The strategy reported when the entity has no parent. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The interface an entity declares its identifier type through. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identifier field, which a child never redeclares. */
    private static final String ID_FIELD = "id";

    /** The annotation carrying the entity's generation configuration. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The annotation member holding the nested entity configuration. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The entity-only annotation, which carries its configuration under {@code value}. */
    private static final String ENTITY_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity";

    /** The member {@code @GenerateEntity} holds its entity configuration in. */
    private static final String VALUE_ATTR = "value";

    private SourceParentEntityResolver() {

        // Not instantiable
    }

    /**
     * Resolves the declared parent, or reports no parent when none was
     * declared or the name does not resolve.
     *
     * @param  parentFqn        the declared parent's qualified name, empty
     *                          when none was declared
     * @param  entitySuffix     the suffix the generated entity class carries
     * @param  properties       the child's own resolved properties
     * @param  excludedPackages annotation packages never propagated
     * @param  environment      the host compiler services
     * @param  extensions       the registered persistence extensions
     * @return                  the resolution, never {@code null}
     */
    public static Resolution resolve(
        final String parentFqn, final String entitySuffix, final List<PropertyDescriptor> properties,
        final Set<String> excludedPackages, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        return resolve(parentFqn, new ParentNaming(entitySuffix, null, INHERITANCE_NONE), properties, excludedPackages,
            environment, extensions);
    }

    /**
     * Resolves the declared parent the way {@link #resolve(String, String, List, Set, SourceEnvironment,
     * EntityGenerationExtensions)} does, for a front end that places every entity of a unit in one package and
     * names a default strategy for the hierarchies that declare none.
     *
     * @param  parentFqn        the declared parent's qualified name, empty when none was declared
     * @param  naming           where the parent's generated class lives and the strategy to assume
     * @param  properties       the child's own resolved properties
     * @param  excludedPackages annotation packages never propagated
     * @param  environment      the host compiler services
     * @param  extensions       the registered persistence extensions
     * @return                  the resolution, never {@code null}
     */
    public static Resolution resolve(
        final String parentFqn, final ParentNaming naming, final List<PropertyDescriptor> properties,
        final Set<String> excludedPackages, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        final String entitySuffix = naming.entitySuffix();

        if (parentFqn.isEmpty()) {

            return new Resolution(null, INHERITANCE_NONE, properties, List.of());
        }
        final Optional<SourceType> parentType = environment.findType(parentFqn);

        if (parentType.isEmpty()) {

            return new Resolution(null, INHERITANCE_NONE, properties, List.of());
        }
        final SourceType parent = parentType.get();
        final String parentPackage;

        if (naming.packageName() == null) {

            parentPackage = parent.packageName();
        } else {

            parentPackage = naming.packageName();
        }
        final ClassName parentEntityType = ClassName.get(parentPackage, parent.simpleName() + entitySuffix);
        final List<PropertyDescriptor> parentProperties
            = SourcePropertyReader.read(parent, IDENTIFIABLE_FQN, Set.of(ID_FIELD), excludedPackages, extensions);

        return new Resolution(parentEntityType, strategyOf(parent, naming.fallbackStrategy()),
            childOnly(parentProperties, properties), parentProperties);
    }

    // A parent declared with @GenerateEntity rather than @GenerateStack carries its strategy there; reading
    // only the stack annotation mistook such a hierarchy for none, and its subtypes for standalone tables.
    private static String strategyOf(final SourceType parent, final String fallbackStrategy) {

        final String stackStrategy
            = SourceEntityConfigReader.read(parent, STACK_ANNOTATION, ENTITY_CONFIG_ATTR).inheritanceStrategy();

        if (!stackStrategy.isEmpty()) {

            return stackStrategy;
        }
        final String entityStrategy
            = SourceEntityConfigReader.read(parent, ENTITY_ANNOTATION, VALUE_ATTR).inheritanceStrategy();

        if (entityStrategy.isEmpty()) {

            return fallbackStrategy;
        }
        return entityStrategy;
    }

    private static List<PropertyDescriptor> childOnly(
        final List<PropertyDescriptor> parentProperties, final List<PropertyDescriptor> properties) {

        final Set<String> inherited = new HashSet<>();
        inherited.add(ID_FIELD);

        for (final PropertyDescriptor property: parentProperties) {

            inherited.add(property.fieldName());
        }
        return properties.stream().filter(property -> !inherited.contains(property.fieldName())).toList();
    }

    /**
     * How a front end names the generated class of a parent and what it assumes of a hierarchy that declares no
     * strategy.
     *
     * @param entitySuffix     the suffix the generated entity class carries.
     * @param packageName      the package the parent's generated class lives in, or {@code null} for the package of
     *                         the parent's own declaration.
     * @param fallbackStrategy the strategy of a parent that declares none.
     */
    public record ParentNaming(String entitySuffix, @Nullable String packageName, String fallbackStrategy) {}

    /**
     * The resolved parent of one entity.
     *
     * @param  entityType          the parent entity class name, or
     *                             {@code null} when there is no parent
     * @param  inheritanceStrategy the parent's inheritance strategy
     * @param  filteredProperties  the child-only properties
     * @param  parentProperties    the parent's non-ID properties
     * @author                     Malcolm Rozé
     * @since                      0.9.0
     */
    public record Resolution(
        @Nullable ClassName entityType, String inheritanceStrategy, List<PropertyDescriptor> filteredProperties,
        List<PropertyDescriptor> parentProperties) {

        /**
         * Creates a resolution with defensive copies of both property lists.
         *
         * @param entityType          the parent entity class name, or
         *                            {@code null} when there is no parent
         * @param inheritanceStrategy the parent's inheritance strategy
         * @param filteredProperties  the child-only properties
         * @param parentProperties    the parent's non-ID properties
         */
        public Resolution {

            filteredProperties = List.copyOf(filteredProperties);
            parentProperties = List.copyOf(parentProperties);
        }

        /**
         * Projects this resolution to the neutral {@link ParentLink}.
         *
         * @return the parent link, or {@code null} when there is no parent
         */
        @Nullable
        public ParentLink toParentLink() {

            if (entityType == null) {

                return null;
            }
            return new ParentLink(entityType, inheritanceStrategy, parentProperties);
        }
    }
}
