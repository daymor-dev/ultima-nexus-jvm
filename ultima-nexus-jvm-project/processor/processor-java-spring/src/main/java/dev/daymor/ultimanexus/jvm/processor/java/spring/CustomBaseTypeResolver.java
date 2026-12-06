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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.BaseTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAttributeReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves entity metadata when the annotation is placed on a
 * custom base type (interface or abstract class) rather than on
 * the entity itself.
 *
 * <p>
 * Handles entity name resolution (explicit attribute or
 * convention-based suffix stripping), entity type lookup, custom
 * dependency detection, and operation inference from extended
 * framework interfaces.
 * </p>
 *
 * {@snippet :
 *
 * ResolutionTarget target = new ResolutionTarget(fqn, layerSuffix, className, entityAttr);
 *
 * EntityMetadata metadata
 *     = CustomBaseTypeResolver.resolve(baseTypeElement, target, environment, operations, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the diagnostic calls on the neutral environment as unguarded logging; they are
// compile-time diagnostics that must always be reported, so there is no level to guard on.
@SuppressWarnings("PMD.GuardLogStatement")
final class CustomBaseTypeResolver {

    /** The Identifiable interface FQN. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The id field name. */
    private static final String ID_FIELD_NAME = "id";

    /** The prefix a dependency accessor carries. */
    private static final String GETTER_PREFIX = "get";

    /** The return type a method with no result reports. */
    private static final String VOID_TYPE = "void";

    /** The entity class suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Default inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** Default discriminator column name. */
    private static final String DEFAULT_DISCRIMINATOR = "dtype";

    /** The annotation attribute for package. */
    private static final String ATTR_PACKAGE_NAME = "packageName";

    /** Package prefixes to exclude. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", "dev.daymor.ultimanexus.jvm.annotation");

    private CustomBaseTypeResolver() {

        // Not instantiable
    }

    /**
     * Determines if the annotated type is a custom base type.
     *
     * @param  type        the annotated declaration
     * @param  entityAttr  the entity attribute value
     * @param  className   the class simple name
     * @param  layerSuffix the layer suffix
     * @return             {@code true} if custom base mode
     */
    static boolean isCustomBase(
        final SourceType type, final String entityAttr, final String className, final String layerSuffix) {

        if (!entityAttr.isEmpty()) {

            return true;
        }
        final SourceShape shape = type.shape();
        final boolean isInterfaceOrAbstract = shape == SourceShape.INTERFACE || shape == SourceShape.ABSTRACT_CLASS;

        return isInterfaceOrAbstract && className.endsWith(layerSuffix);
    }

    /**
     * Resolves metadata for a custom base type.
     *
     * @param  baseTypeElement the custom base type
     * @param  target          what to resolve — the annotation FQN,
     *                         the layer suffix, the base type
     *                         class name, and the
     *                         {@code entity} attribute value
     * @param  environment     the host compiler services
     * @param  operations      the CRUD operations from the
     *                         annotation
     * @param  extensions      the registered persistence
     *                         extensions
     * @return                 the metadata, or null
     */
    static @Nullable EntityMetadata resolve(
        final SourceType baseTypeElement, final ResolutionTarget target, final SourceEnvironment environment,
        final CrudOperationSet operations, final EntityGenerationExtensions extensions) {

        final String entityName = resolveEntityName(target.entityAttr(), target.className(), target.layerSuffix());

        if (entityName.isEmpty()) {

            environment.error(
                "Cannot resolve entity name from '" + target.className() + "'. Specify the entity attribute.",
                baseTypeElement);
            return null;
        }

        final SourceType entityType = findEntityType(baseTypeElement, entityName, environment);

        if (entityType == null) {

            return null;
        }

        final String resolvedName = entityType.simpleName();
        return buildMetadata(baseTypeElement, entityType, resolvedName, target.annotationFqn(), environment, operations,
            extensions);
    }

    private static String resolveEntityName(final String entityAttr, final String className, final String layerSuffix) {

        if (!entityAttr.isEmpty()) {

            return entityAttr;
        }
        return className.substring(0, className.length() - layerSuffix.length());
    }

    private static @Nullable SourceType findEntityType(
        final SourceType baseTypeElement, final String entityName, final SourceEnvironment environment) {

        final String basePackage = baseTypeElement.packageName();
        final Optional<SourceType> inPackage = environment.findType(basePackage + "." + entityName);

        if (inPackage.isPresent()) {

            return inPackage.get();
        }
        final Optional<SourceType> byName = environment.findType(entityName);

        if (byName.isPresent()) {

            return byName.get();
        }
        environment.error("Cannot find entity type '" + entityName + "' in package '" + basePackage + "'.",
            baseTypeElement);
        return null;
    }

    private static @Nullable EntityMetadata buildMetadata(
        final SourceType baseTypeElement, final SourceType entityTypeElement, final String entityName, final String fqn,
        final SourceEnvironment environment, final CrudOperationSet annotationOps,
        final EntityGenerationExtensions extensions) {

        final SourceKind sourceKind = SourceKind.resolve(entityTypeElement);
        final TypeName idType = SourceAnnotations.resolveIdType(entityTypeElement, IDENTIFIABLE_FQN, ID_FIELD_NAME);

        if (idType == null) {

            environment.error("Cannot resolve ID type for entity '" + entityName + "'.", baseTypeElement);
            return null;
        }

        TypeName boxedIdType = idType;

        if (idType.isPrimitive()) {

            boxedIdType = idType.box();
        }

        final String basePackage = baseTypeElement.packageName();
        final String customPackage = SourceAttributeReader.readStringAttribute(baseTypeElement, fqn, ATTR_PACKAGE_NAME);

        final String resolvedPackage;

        if (customPackage.isEmpty()) {

            resolvedPackage = basePackage;
        } else {

            resolvedPackage = customPackage;
        }

        final List<PropertyDescriptor> properties = SourcePropertyReader.read(entityTypeElement, IDENTIFIABLE_FQN,
            Set.of(ID_FIELD_NAME), EXCLUDED_PACKAGES, extensions);

        final CrudOperationSet inferred = InterfaceToOperationMapper.inferFromInterfaces(baseTypeElement);
        final CrudOperationSet operations;

        if (inferred != null) {

            operations = inferred;
        } else {

            operations = annotationOps;
        }

        final String path = SourceAttributeReader.readStringAttribute(baseTypeElement, fqn, "value");
        final String restPath;

        if (path.isEmpty()) {

            restPath = NamingConventions.toRestPath(entityName);
        } else {

            restPath = path;
        }

        final String tableName = NamingConventions.toSnakeCase(entityName);
        final boolean isInterface = baseTypeElement.shape() == SourceShape.INTERFACE;
        final List<CustomDependency> customDeps = detectCustomDependencies(baseTypeElement);

        return EntityMetadata.builder()
            .naming(resolvedPackage, entityName, entityTypeElement.className(),
                ClassName.get(resolvedPackage, entityName + ENTITY_SUFFIX))
            .idTypeInfo(idType, boxedIdType)
            .propertyCatalog(properties, List.of())
            .api(operations, restPath)
            .persistence(tableName, sourceKind, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .baseTypeInfo(new BaseTypeInfo(baseTypeElement.className(), isInterface, customDeps))
            .build();
    }

    /**
     * Detects abstract getter methods on the base type that
     * represent custom dependencies.
     *
     * @param  baseTypeElement the custom base type
     * @return                 the custom dependencies
     */
    static List<CustomDependency> detectCustomDependencies(final SourceType baseTypeElement) {

        final List<CustomDependency> deps = new ArrayList<>();

        for (final SourceMethod method: baseTypeElement.methods()) {

            if (!isDependencyAccessor(method)) {

                continue;
            }
            final String methodName = method.simpleName();
            final String fieldName = NamingConventions.decapitalize(methodName.substring(GETTER_PREFIX.length()));
            final TypeName typeName
                = ClassName.bestGuess(NamingConventions.stripGenerics(method.returnType().qualifiedName()));
            deps.add(new CustomDependency(typeName, fieldName, methodName));
        }
        return deps;
    }

    private static boolean isDependencyAccessor(final SourceMethod method) {

        final String methodName = method.simpleName();

        return method.isAbstract()
            && method.parameters().isEmpty()
            && !VOID_TYPE.equals(method.returnType().qualifiedName())
            && methodName.startsWith(GETTER_PREFIX)
            && !InterfaceToOperationMapper.isFrameworkGetter(methodName);
    }

    /**
     * Bundles the annotation-side inputs to
     * {@link #resolve(TypeElement, ResolutionTarget, ProcessingEnvironment, CrudOperationSet, EntityGenerationExtensions)}
     * — the annotation FQN, the layer suffix, the base type's
     * simple name, and the value of the annotation's
     * {@code entity} attribute. Grouping them keeps the resolver's
     * parameter count within the checkstyle limit and groups
     * semantically related inputs.
     *
     * @param  annotationFqn the annotation FQN
     * @param  layerSuffix   the layer suffix
     * @param  className     the base type's simple name
     * @param  entityAttr    the {@code entity} attribute value
     *                       (empty when absent)
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    record ResolutionTarget(String annotationFqn, String layerSuffix, String className, String entityAttr) {}
}
