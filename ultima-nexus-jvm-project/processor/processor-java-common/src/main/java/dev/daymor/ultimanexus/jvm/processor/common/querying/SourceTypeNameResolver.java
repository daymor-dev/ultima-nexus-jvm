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

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the JavaPoet type of an entity's identifier, from a language-neutral
 * source model.
 *
 * <p>
 * An entity with no detectable {@code id} member degrades to
 * {@link TypeName#OBJECT} rather than failing the round: the codegen pipeline
 * still produces a typed component, and callers cast downstream where needed.
 * </p>
 *
 * {@snippet :
 *
 * TypeName idType = SourceTypeNameResolver.entityIdType(entity);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceTypeNameResolver {

    /** The conventional identifier property name. */
    private static final String ID_PROPERTY = "id";

    private SourceTypeNameResolver() {

        // Not instantiable
    }

    /**
     * Returns the type of the {@code id} member declared on the entity.
     *
     * @param  targetEntity the entity whose identifier type is requested
     * @return              the identifier's type, or {@link TypeName#OBJECT}
     */
    static TypeName entityIdType(final SourceType targetEntity) {

        for (final SourceProperty property: targetEntity.properties()) {

            if (ID_PROPERTY.equals(property.simpleName())) {

                return property.type().typeName().box();
            }
        }
        return TypeName.OBJECT;
    }
}
