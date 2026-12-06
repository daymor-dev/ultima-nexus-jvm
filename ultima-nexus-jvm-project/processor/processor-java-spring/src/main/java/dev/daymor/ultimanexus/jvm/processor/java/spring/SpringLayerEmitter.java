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

import java.util.List;
import java.util.Set;
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits one hexagonal layer class for a declaration that asked for it,
 * independently of the source language.
 *
 * <p>
 * The per-layer annotations differ only in the name they are written as, the
 * suffix the generated class carries, and which generator renders it. Holding
 * the shared reading here lets each front end contribute just its discovery,
 * and keeps the layers identical whichever language declared them.
 * </p>
 *
 * {@snippet :
 *
 * SpringLayerEmitter emitter = new SpringLayerEmitter(spec, extensions);
 *
 * emitter.emit(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the diagnostic calls on the neutral environment as unguarded logging; they are
// compile-time diagnostics that must always be reported, so there is no level to guard on.
@SuppressWarnings("PMD.GuardLogStatement")
public final class SpringLayerEmitter {

    /** The package every framework annotation is declared in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The domain package containing the Identifiable interface. */
    private static final String IDENTIFIABLE_QUALIFIED_NAME
        = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The id field name. */
    private static final String ID_FIELD_NAME = "id";

    /** The entity class suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Default inheritance strategy (no inheritance). */
    private static final String INHERITANCE_NONE = "NONE";

    /** Default discriminator column name. */
    private static final String DEFAULT_DISCRIMINATOR_COLUMN = "dtype";

    /** The annotation attribute name for package. */
    private static final String ATTR_PACKAGE_NAME = "packageName";

    /** Package prefixes to exclude from annotation propagation. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /** What distinguishes this layer from the others. */
    private final LayerSpec spec;

    /** The registered persistence extensions. */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates an emitter for one layer.
     *
     * @param layerSpec       what distinguishes this layer
     * @param layerExtensions the registered persistence extensions
     */
    public SpringLayerEmitter(final LayerSpec layerSpec, final EntityGenerationExtensions layerExtensions) {

        this.spec = layerSpec;
        this.extensions = layerExtensions;
    }

    /**
     * Emits the layer class for one declaration, when its metadata resolves.
     *
     * @param type              the annotated declaration
     * @param sourceEnvironment the host compiler services
     */
    public void emit(final SourceType type, final SourceEnvironment sourceEnvironment) {

        final EntityMetadata metadata = resolveMetadata(type, sourceEnvironment);

        if (metadata != null) {

            sourceEnvironment.output().write(spec.generator().apply(metadata), type);
        }
    }

    EntityMetadata resolveMetadata(final SourceType source, final SourceEnvironment environment) {

        final String fqn = ANNOTATION_PACKAGE + "." + spec.annotationSimpleName();
        final String entityAttr = SourceAttributeReader.readClassAttribute(source, fqn, "entity");
        final String className = source.simpleName();

        if (CustomBaseTypeResolver.isCustomBase(source, entityAttr, className, spec.layerSuffix())) {

            final CustomBaseTypeResolver.ResolutionTarget target
                = new CustomBaseTypeResolver.ResolutionTarget(fqn, spec.layerSuffix(), className, entityAttr);
            return CustomBaseTypeResolver.resolve(source, target, environment, readOperations(source), extensions);
        }
        return resolveEntityMetadata(source, className, fqn, environment);
    }

    /**
     * Reads the {@code operations} attribute from the annotation.
     *
     * @param  typeElement the annotated type element
     * @return             the CRUD operation set
     */
    CrudOperationSet readOperations(final SourceType typeElement) {

        return SourceAttributeReader.readOperations(typeElement, ANNOTATION_PACKAGE + "." + spec.annotationSimpleName(),
            "operations");
    }

    EntityMetadata resolveEntityMetadata(
        final SourceType typeElement, final String className, final String fqn, final SourceEnvironment environment) {

        final SourceKind sourceKind = SourceKind.resolve(typeElement);
        final TypeName idType = resolveIdType(typeElement);

        if (idType == null) {

            environment.error("Cannot resolve ID type for " + className + ".", typeElement);
            return null;
        }

        TypeName boxedIdType = idType;

        if (idType.isPrimitive()) {

            boxedIdType = idType.box();
        }

        final String defaultPackage = typeElement.packageName();
        final String customPackage = SourceAttributeReader.readStringAttribute(typeElement, fqn, ATTR_PACKAGE_NAME);

        final String resolvedPackage;

        if (customPackage.isEmpty()) {

            resolvedPackage = defaultPackage;
        } else {

            resolvedPackage = customPackage;
        }

        final List<PropertyDescriptor> properties = SourcePropertyReader.read(typeElement, IDENTIFIABLE_QUALIFIED_NAME,
            Set.of(ID_FIELD_NAME), EXCLUDED_PACKAGES, extensions);

        final CrudOperationSet operations = readOperations(typeElement);
        final String path = resolvePathAlias(typeElement);
        final String restPath;

        if (path.isEmpty()) {

            restPath = NamingConventions.toRestPath(className);
        } else {

            restPath = path;
        }

        final String tableName = NamingConventions.toSnakeCase(className);

        return EntityMetadata.builder()
            .naming(resolvedPackage, className, typeElement.className(),
                ClassName.get(resolvedPackage, className + ENTITY_SUFFIX))
            .idTypeInfo(idType, boxedIdType)
            .propertyCatalog(properties, List.of())
            .api(operations, restPath)
            .persistence(tableName, sourceKind, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DISCRIMINATOR_COLUMN, ""), PersistenceConfig.EMPTY)
            .build();
    }

    private String resolvePathAlias(final SourceType typeElement) {

        final String fqn = ANNOTATION_PACKAGE + "." + spec.annotationSimpleName();
        return SourceAttributeReader.readStringAttribute(typeElement, fqn, "value");
    }

    private static TypeName resolveIdType(final SourceType typeElement) {

        return SourceAnnotations.resolveIdType(typeElement, IDENTIFIABLE_QUALIFIED_NAME, ID_FIELD_NAME);
    }

    /**
     * What distinguishes one hexagonal layer from another.
     *
     * @param  annotationSimpleName the annotation's simple name
     * @param  layerSuffix          the suffix the generated class carries
     * @param  generator            renders the layer from resolved metadata
     * @author                      Malcolm Rozé
     * @since                       0.9.0
     */
    public record LayerSpec(
        String annotationSimpleName, String layerSuffix, Function<EntityMetadata, JavaFile> generator) {}
}
