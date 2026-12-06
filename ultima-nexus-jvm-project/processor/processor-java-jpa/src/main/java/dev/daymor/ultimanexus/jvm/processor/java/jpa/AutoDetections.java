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

import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Bundles the configurations resolved by the various
 * entity-shape auto-detectors: {@code @Schema},
 * {@code @BusinessKey}, auto-detected element collections,
 * auto-detected / explicit {@code @JsonColumn} fields, the
 * {@code @Persistence} Hibernate tuning knobs, and the
 * {@code @Cached} JPA-tier caching knobs.
 *
 * {@snippet :
 *
 * AutoDetections detections = new AutoDetections(SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, Map.of(), Map.of(),
 *     PersistenceConfig.EMPTY, CachedConfig.disabled());
 * }
 *
 * @param  schemaConfig       the resolved {@code @Schema}
 *                            configuration (indexes, unique
 *                            constraints, check constraints)
 * @param  businessKeyConfig  the resolved {@code @BusinessKey}
 *                            / {@code @NaturalId}
 *                            configuration
 * @param  elementCollections auto-detected element-collection
 *                            descriptors keyed by
 *                            record-component name (defensive
 *                            copy)
 * @param  jsonColumns        resolved JSON-column descriptors
 *                            keyed by record-component name
 *                            (defensive copy)
 * @param  persistenceConfig  the resolved {@code @Persistence}
 *                            configuration (dynamicInsert,
 *                            dynamicUpdate)
 * @param  cachedConfig       the resolved {@code @Cached}
 *                            configuration (drives JPA L2
 *                            {@code @Cache} / {@code @NaturalIdCache}
 *                            / collection-cache emission)
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
public record AutoDetections(
    SchemaConfig schemaConfig, BusinessKeyConfig businessKeyConfig,
    Map<String, ElementCollectionDescriptor> elementCollections, Map<String, JsonColumnDescriptor> jsonColumns,
    PersistenceConfig persistenceConfig, CachedConfig cachedConfig) {

    /** Empty detections — all knobs unset. */
    public static final AutoDetections EMPTY = new AutoDetections(SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, Map.of(),
        Map.of(), PersistenceConfig.EMPTY, CachedConfig.disabled());

    /**
     * Creates an auto-detections bundle with defensive copies
     * of the map contents.
     *
     * @param schemaConfig       the schema config
     * @param businessKeyConfig  the business-key config
     * @param elementCollections the element-collection
     *                           descriptors
     * @param jsonColumns        the JSON-column descriptors
     * @param persistenceConfig  the persistence config
     * @param cachedConfig       the cached config
     */
    public AutoDetections {

        elementCollections = Map.copyOf(elementCollections);
        jsonColumns = Map.copyOf(jsonColumns);
    }
}
