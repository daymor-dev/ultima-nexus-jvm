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
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

/**
 * Configuration record bundling the inputs needed to generate
 * a JPA entity class. Related data is grouped into cohesive
 * sub-records; legacy scalar accessors are exposed as
 * convenience delegates.
 *
 * {@snippet :
 *
 * EntityGeneratorConfig config
 *     = EntityGeneratorConfig.builder().packageName("com.example").entityClassName("CompanyEntity").build();
 * }
 *
 * @param  naming      identity of the generated class
 * @param  flags       per-entity persistence-behaviour flags
 * @param  inheritance the JPA inheritance info
 * @param  idModel     resolved ID-field info, ID-strategy and
 *                     composite-key type
 * @param  properties  the extracted property descriptors
 *                     (defensive copy)
 * @param  detections  the resolved entity-shape auto-detections
 * @param  processing  the processing-time context
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record EntityGeneratorConfig(
    EntityGeneratorNaming naming, PersistenceFlags flags, JpaInheritance inheritance, IdModel idModel,
    List<PropertyDescriptor> properties, AutoDetections detections, ProcessingContext processing) {

    /**
     * Creates a config with a defensive copy of the properties
     * list.
     *
     * @param naming      the naming block
     * @param flags       the persistence flags
     * @param inheritance the inheritance info
     * @param idModel     the ID model
     * @param properties  the properties
     * @param detections  the auto-detections
     * @param processing  the processing context
     */
    public EntityGeneratorConfig {

        properties = List.copyOf(properties);
    }

    /**
     * Returns the target package.
     *
     * @return the package name
     */
    public String packageName() {

        return naming.packageName();
    }

    /**
     * Returns the generated entity's simple name.
     *
     * @return the entity class name
     */
    public String entityClassName() {

        return naming.entityClassName();
    }

    /**
     * Returns the source type's class name.
     *
     * @return the source type class name
     */
    public ClassName sourceTypeName() {

        return naming.sourceTypeName();
    }

    /**
     * Returns the source kind of the annotated type.
     *
     * @return the source kind
     */
    public SourceKind sourceKind() {

        return naming.sourceKind();
    }

    /**
     * Returns the database table name.
     *
     * @return the table name
     */
    public String tableName() {

        return naming.tableName();
    }

    /**
     * Returns whether optimistic locking is enabled.
     *
     * @return the versioned flag
     */
    public boolean versioned() {

        return flags.versioned();
    }

    /**
     * Returns whether auditing is enabled.
     *
     * @return the auditable flag
     */
    public boolean auditable() {

        return flags.auditable();
    }

    /**
     * Returns whether soft-delete is enabled.
     *
     * @return the soft-delete flag
     */
    public boolean softDelete() {

        return flags.softDelete();
    }

    /**
     * Returns whether the entity is tenant-scoped.
     *
     * @return the tenant-scoped flag
     */
    public boolean tenantScoped() {

        return flags.tenantScoped();
    }

    /**
     * Returns the resolved multi-tenancy capability.
     *
     * @return the tenant scope (never {@code null})
     */
    public TenantScope tenantScope() {

        return flags.tenantScope();
    }

    /**
     * Returns the inheritance strategy.
     *
     * @return the inheritance strategy
     */
    public String inheritanceStrategy() {

        return inheritance.strategy();
    }

    /**
     * Returns the discriminator column name.
     *
     * @return the discriminator column
     */
    public String discriminatorColumn() {

        return inheritance.discriminatorColumn();
    }

    /**
     * Returns the discriminator value for child entities.
     *
     * @return the discriminator value
     */
    public String discriminatorValue() {

        return inheritance.discriminatorValue();
    }

    /**
     * Returns the parent entity's class name, or {@code null}
     * when the entity is standalone.
     *
     * @return the parent entity type, or {@code null}
     */
    @Nullable
    public ClassName parentEntityType() {

        final ParentLink parent = inheritance.parent();

        if (parent == null) {

            return null;
        }
        return parent.entityType();
    }

    /**
     * Returns the parent's inheritance strategy, or
     * {@code "NONE"} when the entity is standalone.
     *
     * @return the parent inheritance strategy
     */
    public String parentInheritanceStrategy() {

        final ParentLink parent = inheritance.parent();

        if (parent == null) {

            return "NONE";
        }
        return parent.strategy();
    }

    /**
     * Returns the parent entity's non-ID properties, or an
     * empty list when the entity is standalone.
     *
     * @return the parent properties
     */
    public List<PropertyDescriptor> parentProperties() {

        final ParentLink parent = inheritance.parent();

        if (parent == null) {

            return List.of();
        }
        return parent.properties();
    }

    /**
     * Returns the resolved ID field info.
     *
     * @return the ID field info
     */
    public SourceIdFieldReader.IdField idInfo() {

        return idModel.idFieldInfo();
    }

    /**
     * Returns the resolved ID-generation strategy.
     *
     * @return the ID strategy config
     */
    public IdStrategyConfig idStrategyConfig() {

        return idModel.idStrategyConfig();
    }

    /**
     * Returns the composite-key class name, or {@code null}
     * when a single ID is used.
     *
     * @return the composite-key type, or {@code null}
     */
    @Nullable
    public ClassName compositeKeyType() {

        return idModel.compositeKeyType();
    }

    /**
     * Returns the resolved {@code @Schema} configuration.
     *
     * @return the schema config
     */
    public SchemaConfig schemaConfig() {

        return detections.schemaConfig();
    }

    /**
     * Returns the resolved {@code @BusinessKey} configuration.
     *
     * @return the business-key config
     */
    public BusinessKeyConfig businessKeyConfig() {

        return detections.businessKeyConfig();
    }

    /**
     * Returns the auto-detected element-collection
     * descriptors.
     *
     * @return the element-collection descriptors
     */
    public Map<String, ElementCollectionDescriptor> elementCollections() {

        return detections.elementCollections();
    }

    /**
     * Returns the resolved JSON-column descriptors.
     *
     * @return the JSON-column descriptors
     */
    public Map<String, JsonColumnDescriptor> jsonColumns() {

        return detections.jsonColumns();
    }

    /**
     * Returns the resolved {@code @Persistence} configuration.
     *
     * @return the persistence config
     */
    public PersistenceConfig persistenceConfig() {

        return detections.persistenceConfig();
    }

    /**
     * Returns the resolved {@code @Cached} configuration.
     *
     * @return the cached config
     */
    public CachedConfig cachedConfig() {

        return detections.cachedConfig();
    }

    /**
     * Returns the identity-method builder.
     *
     * @return the identity-method builder
     */
    public AbstractIdentityMethodBuilder identityMethodBuilder() {

        return processing.identityMethodBuilder();
    }

    /**
     * Returns the processor's canonical name.
     *
     * @return the processor canonical name
     */
    public String processorCanonicalName() {

        return processing.processorCanonicalName();
    }

    /**
     * Returns the annotation package prefixes to exclude from
     * propagation.
     *
     * @return the excluded packages
     */
    public Set<String> excludedPackages() {

        return processing.excludedPackages();
    }

    /**
     * Returns whether this entity is a child in a JPA
     * inheritance hierarchy.
     *
     * @return {@code true} if a parent entity type is set
     */
    public boolean hasParentEntity() {

        return inheritance.hasParent();
    }

    /**
     * Creates a new builder for {@link EntityGeneratorConfig}.
     *
     * @return a fresh builder
     */
    public static EntityGeneratorConfigBuilder builder() {

        return new EntityGeneratorConfigBuilder();
    }
}
