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

import java.util.Optional;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Locates the identifier member of a language-neutral declaration.
 *
 * <p>
 * A declaration that holds its own state carries the identifier as a property;
 * an interface or abstract declaration only exposes it through a getter. Both
 * are resolved here so a caller never has to know which shape it was handed.
 * </p>
 *
 * <p>
 * The resolved member is returned alongside its type because it is the element
 * a user's annotations sit on, and later stages read those annotations from it.
 * </p>
 *
 * {@snippet :
 *
 * Optional<SourceIdFieldReader.IdField> id = SourceIdFieldReader.read(sourceType, "id");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceIdFieldReader {

    /** The prefix of a bean-style accessor. */
    private static final String GETTER_PREFIX = "get";

    private SourceIdFieldReader() {

        // Not instantiable
    }

    /**
     * Reads the identifier member with the given name.
     *
     * {@snippet :
     *
     * Optional<SourceIdFieldReader.IdField> id = SourceIdFieldReader.read(sourceType, "id");
     * }
     *
     * @param  sourceType the declaration to inspect.
     * @param  fieldName  the name of the identifier member.
     * @return            the resolved identifier, or empty when the
     *                    declaration has no such member.
     */
    public static Optional<IdField> read(final SourceType sourceType, final String fieldName) {

        if (sourceType.shape() == SourceShape.INTERFACE || sourceType.shape() == SourceShape.ABSTRACT_CLASS) {

            return readFromGetter(sourceType, fieldName);
        }
        return readFromProperties(sourceType, fieldName);
    }

    private static Optional<IdField> readFromProperties(final SourceType sourceType, final String fieldName) {

        return sourceType.properties()
            .stream()
            .filter(property -> fieldName.equals(property.simpleName()))
            .findFirst()
            .map(property -> new IdField(property.type().typeName(), property));
    }

    private static Optional<IdField> readFromGetter(final SourceType sourceType, final String fieldName) {

        final String getterName = GETTER_PREFIX + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);

        return sourceType.methods()
            .stream()
            .filter(method -> getterName.equals(method.simpleName()) && method.parameters().isEmpty())
            .findFirst()
            .map(method -> new IdField(method.returnType().typeName(), method));
    }

    /**
     * The resolved identifier type paired with the member declaring it.
     *
     * <p>
     * The member is kept because user annotations sit on it — a record
     * component, a field, or a getter — and later stages read them from there.
     * </p>
     *
     * {@snippet :
     *
     * IdField id = SourceIdFieldReader.read(sourceType, "id").orElseThrow();
     *
     * TypeName type = id.type();
     * }
     *
     * @param  type    the identifier type.
     * @param  element the member carrying the user's annotations.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record IdField(TypeName type, SourceElement element) {}
}
