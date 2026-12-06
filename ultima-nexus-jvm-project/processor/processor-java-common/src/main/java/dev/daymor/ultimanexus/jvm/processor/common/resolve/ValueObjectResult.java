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

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Result of resolving {@code @ValueObject} annotations on a type.
 *
 * <p>
 * Contains a rewritten property list (grouped fields removed,
 * single embedded properties added) and the embeddable type
 * infos for code generation.
 * </p>
 *
 * {@snippet :
 *
 * ValueObjectResult result = ValueObjectResolver.resolve(typeElement, properties, "com.example");
 *
 * List<PropertyDescriptor> rewritten = result.rewrittenProperties();
 *
 * List<EmbeddableTypeInfo> embeddables = result.embeddableTypes();
 * }
 *
 * @param  rewrittenProperties the properties with grouped fields
 *                             replaced by single embedded
 *                             properties
 * @param  embeddableTypes     the embeddable type infos for each
 *                             {@code @ValueObject} group
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record ValueObjectResult(
    List<PropertyDescriptor> rewrittenProperties, List<EmbeddableTypeInfo> embeddableTypes) {

    /**
     * Creates a value object result with defensive copies.
     *
     * @param rewrittenProperties the rewritten properties
     * @param embeddableTypes     the embeddable types
     */
    public ValueObjectResult {

        rewrittenProperties = List.copyOf(rewrittenProperties);
        embeddableTypes = List.copyOf(embeddableTypes);
    }
}
