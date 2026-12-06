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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Collects {@link EmbeddableTypeInfo} placeholders for properties
 * classified as auto-embeddable value objects. Properties of the
 * placeholder are filled in later by the processor that has access
 * to the {@code TypeElement} of the auto-embeddable source type.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EmbeddableDetector {

    /** The suffix for generated embeddable class names. */
    private static final String EMBEDDABLE_SUFFIX = "Embeddable";

    private EmbeddableDetector() {

        // Not instantiable
    }

    static void collect(
        final PropertyDescriptor property, final String targetPackage, final List<EmbeddableTypeInfo> result) {

        if (!(property.type() instanceof final ClassName sourceClassName)) {

            return;
        }

        final String embeddableName = sourceClassName.simpleName() + EMBEDDABLE_SUFFIX;
        final ClassName generatedName = ClassName.get(targetPackage, embeddableName);

        final boolean alreadyCollected
            = result.stream().anyMatch(info -> info.generatedClassName().equals(generatedName));

        if (alreadyCollected) {

            return;
        }
        result.add(new EmbeddableTypeInfo(generatedName, sourceClassName, List.of(), List.of(), false, List.of(),
            property.fieldName(), GetterNames.OwnerShape.BEAN));
    }
}
