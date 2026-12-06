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

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * The result of property extraction, containing both the
 * property descriptors and any auto-detected embeddable type
 * information needed for code generation.
 *
 * {@snippet :
 *
 * ExtractionResult result = SourcePropertyReader.extractWithEmbeddables(typeElement, excludeQualifiedName,
 *     excludedFieldNames, excludedPackages, targetPackage, extensions);
 *
 * List<PropertyDescriptor> props = result.properties();
 *
 * List<EmbeddableTypeInfo> embeddables = result.embeddableTypes();
 * }
 *
 * @param  properties      the extracted property descriptors
 * @param  embeddableTypes the auto-detected embeddable types
 *                         that need class generation
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record ExtractionResult(List<PropertyDescriptor> properties, List<EmbeddableTypeInfo> embeddableTypes) {

    /**
     * Creates an extraction result with defensive copies.
     *
     * @param properties      the properties
     * @param embeddableTypes the embeddable types
     */
    public ExtractionResult {

        properties = List.copyOf(properties);
        embeddableTypes = List.copyOf(embeddableTypes);
    }
}
