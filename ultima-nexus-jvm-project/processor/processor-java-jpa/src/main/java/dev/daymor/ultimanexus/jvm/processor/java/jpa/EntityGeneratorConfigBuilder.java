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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;

/**
 * Fluent builder for {@link EntityGeneratorConfig}. Accepts
 * either the bundled sub-records or decomposed scalar inputs,
 * assembling the final {@link EntityGeneratorConfig} on
 * {@link #build()}.
 *
 * {@snippet :
 *
 * EntityGeneratorConfig config = EntityGeneratorConfig.builder()
 *     .naming(new EntityGeneratorNaming("com.example", "CompanyEntity", sourceTypeName, SourceKind.RECORD, "company"))
 *     .idModel(new IdModel(idInfo, IdStrategyConfig.DEFAULT, null))
 *     .processing(new ProcessingContext(identityBuilder, processorName, excludedPackages, false))
 *     .build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
public final class EntityGeneratorConfigBuilder {

    /** The naming identity (package, class names, table, etc.). */
    @Nullable
    private EntityGeneratorNaming naming;

    /** Persistence behaviour flags. */
    private PersistenceFlags flags = PersistenceFlags.NONE;

    /** JPA inheritance info (strategy + optional parent link). */
    private JpaInheritance inheritance = JpaInheritance.NONE;

    /** Resolved ID model (field info, strategy, composite key). */
    @Nullable
    private IdModel idModel;

    /** Extracted property descriptors (defensive copy on set). */
    private List<PropertyDescriptor> properties = List.of();

    /** Entity-shape auto-detections bundle. */
    private AutoDetections detections = AutoDetections.EMPTY;

    /** Processing-time context. */
    @Nullable
    private ProcessingContext processing;

    EntityGeneratorConfigBuilder() {}

    /**
     * Sets the naming identity.
     *
     * @param  value the naming
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder naming(final EntityGeneratorNaming value) {

        naming = value;
        return this;
    }

    /**
     * Sets the naming identity from its five scalar
     * attributes.
     *
     * @param  packageName     the package name
     * @param  entityClassName the entity class name
     * @param  sourceTypeName  the source type name
     * @param  sourceKind      the source kind
     * @param  tableName       the table name
     * @return                 this builder
     */
    public EntityGeneratorConfigBuilder naming(
        final String packageName, final String entityClassName, final ClassName sourceTypeName,
        final SourceKind sourceKind, final String tableName) {

        naming = new EntityGeneratorNaming(packageName, entityClassName, sourceTypeName, sourceKind, tableName);
        return this;
    }

    /**
     * Sets the persistence-behaviour flags.
     *
     * @param  value the flags
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder flags(final PersistenceFlags value) {

        flags = value;
        return this;
    }

    /**
     * Sets the JPA inheritance info.
     *
     * @param  value the inheritance info
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder inheritance(final JpaInheritance value) {

        inheritance = value;
        return this;
    }

    /**
     * Sets the JPA inheritance info from its three scalar
     * attributes and an optional parent link.
     *
     * @param  strategy            the inheritance strategy
     * @param  discriminatorColumn the discriminator column
     * @param  discriminatorValue  the discriminator value
     * @param  parent              the parent link (may be
     *                             {@code null})
     * @return                     this builder
     */
    public EntityGeneratorConfigBuilder inheritance(
        final String strategy, final String discriminatorColumn, final String discriminatorValue,
        @Nullable final ParentLink parent) {

        inheritance
            = new JpaInheritance(new InheritanceInfo(strategy, discriminatorColumn, discriminatorValue), parent);
        return this;
    }

    /**
     * Sets the ID model.
     *
     * @param  value the ID model
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder idModel(final IdModel value) {

        idModel = value;
        return this;
    }

    /**
     * Sets the ID model from its scalar parts.
     *
     * @param  idInfo           the ID field info
     * @param  idStrategyConfig the ID-strategy config
     * @param  compositeKeyType the composite key type, or
     *                          {@code null}
     * @return                  this builder
     */
    public EntityGeneratorConfigBuilder idModel(
        final SourceIdFieldReader.IdField idInfo, final IdStrategyConfig idStrategyConfig,
        @Nullable final ClassName compositeKeyType) {

        idModel = new IdModel(idInfo, idStrategyConfig, compositeKeyType);
        return this;
    }

    /**
     * Sets the properties.
     *
     * @param  value the properties
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder properties(final List<PropertyDescriptor> value) {

        properties = List.copyOf(value);
        return this;
    }

    /**
     * Sets the auto-detections bundle.
     *
     * @param  value the detections
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder detections(final AutoDetections value) {

        detections = value;
        return this;
    }

    /**
     * Sets the processing-time context.
     *
     * @param  value the processing context
     * @return       this builder
     */
    public EntityGeneratorConfigBuilder processing(final ProcessingContext value) {

        processing = value;
        return this;
    }

    /**
     * Sets the processing context from its scalar parts, with setter
     * emission disabled (the getter-only default). Callers that need
     * public setters on patchable scalar fields build a
     * {@link ProcessingContext} with {@code emitMutableScalars = true}
     * and pass it to {@link #processing(ProcessingContext)} directly.
     *
     * @param  identityMethodBuilder  the identity-method builder
     * @param  processorCanonicalName the processor canonical
     *                                name
     * @param  excludedPackages       the excluded packages
     * @return                        this builder
     */
    public EntityGeneratorConfigBuilder processing(
        final AbstractIdentityMethodBuilder identityMethodBuilder, final String processorCanonicalName,
        final Set<String> excludedPackages) {

        return processing(
            new ProcessingContext(identityMethodBuilder, processorCanonicalName, excludedPackages, false));
    }

    /**
     * Builds the {@link EntityGeneratorConfig} instance.
     *
     * @return the constructed config
     */
    public EntityGeneratorConfig build() {

        if (naming == null || idModel == null || processing == null) {

            throw new IllegalStateException("naming, idModel, and processing are required");
        }
        return new EntityGeneratorConfig(naming, flags, inheritance, idModel, properties, detections, processing);
    }
}
