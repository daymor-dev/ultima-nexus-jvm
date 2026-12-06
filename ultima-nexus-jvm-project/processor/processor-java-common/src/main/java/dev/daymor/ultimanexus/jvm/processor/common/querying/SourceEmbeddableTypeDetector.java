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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Recognises the type a property points at as an embeddable whose leaves
 * flatten into the owning entity's queryable surface.
 *
 * <p>
 * An extension may claim a type explicitly. Absent a claim, a user-authored
 * record or class that is neither a platform type nor an entity is treated as
 * an embeddable, because such a type carries part of the owner's state and has
 * no identity of its own to query by.
 * </p>
 *
 * {@snippet :
 *
 * Optional<SourceType> embeddable = SourceEmbeddableTypeDetector.resolve(property.type(), extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceEmbeddableTypeDetector {

    /** Package prefixes whose types are platform-supplied, never embeddables. */
    private static final List<String> PLATFORM_PACKAGE_PREFIXES
        = List.of("java.", "javax.", "jakarta.", "org.jspecify.");

    private SourceEmbeddableTypeDetector() {

        // Not instantiable
    }

    /**
     * Resolves the referenced type when it is a recognised embeddable.
     *
     * @param  typeRef    the referenced type, which may point at no declaration
     * @param  extensions the registered persistence extensions
     * @return            the embeddable declaration, or empty when it is not one
     */
    static Optional<SourceType> resolve(final SourceTypeRef typeRef, final EntityGenerationExtensions extensions) {

        return typeRef.declaration().filter(candidate -> isEmbeddable(candidate, extensions));
    }

    private static boolean isEmbeddable(final SourceType candidate, final EntityGenerationExtensions extensions) {

        return extensions.anyMatch(extension -> extension.isEmbeddableType(candidate))
            || isAutoEmbeddable(candidate, extensions);
    }

    private static boolean isAutoEmbeddable(final SourceType candidate, final EntityGenerationExtensions extensions) {

        final SourceShape shape = candidate.shape();
        final boolean structural
            = shape == SourceShape.RECORD || shape == SourceShape.CONCRETE_CLASS || shape == SourceShape.ABSTRACT_CLASS;

        return structural && !isPlatformType(candidate) && !SourceEntityTypeDetector.isEntity(candidate, extensions);
    }

    private static boolean isPlatformType(final SourceType candidate) {

        final String qualifiedName = candidate.qualifiedName();

        for (final String prefix: PLATFORM_PACKAGE_PREFIXES) {

            if (qualifiedName.startsWith(prefix)) {

                return true;
            }
        }
        return false;
    }
}
