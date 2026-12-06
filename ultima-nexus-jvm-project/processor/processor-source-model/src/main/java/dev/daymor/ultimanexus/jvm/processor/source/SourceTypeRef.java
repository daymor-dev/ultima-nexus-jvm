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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.TypeName;

/**
 * A language-neutral reference to a type as written at a use site.
 *
 * <p>
 * This is the seam where a source language's type system is translated into the
 * JavaPoet {@link TypeName} the generators emit. Kotlin types are mapped to
 * their JVM counterparts by the implementation — {@code String} to
 * {@code java.lang.String}, {@code Int} to {@code int}, {@code List<T>} to
 * {@code java.util.List<T>} — so no generator ever sees a Kotlin type.
 * </p>
 *
 * {@snippet :
 *
 * TypeName emitted = property.type().typeName();
 *
 * boolean isUuid = property.type().qualifiedName().equals("java.util.UUID");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceTypeRef {

    /**
     * Returns the JavaPoet type used when emitting this type in generated Java.
     *
     * @return the emitted type name
     */
    TypeName typeName();

    /**
     * Returns the fully qualified name of the referenced type, erased of any
     * type arguments.
     *
     * @return the erased qualified name
     */
    String qualifiedName();

    /**
     * Returns the type arguments written at this use site.
     *
     * @return the type arguments, empty when the type is not parameterized
     */
    List<SourceTypeRef> typeArguments();

    /**
     * Resolves the declaration this reference points at, when it is a type
     * declared in the compilation unit rather than a primitive or array.
     *
     * @return the referenced declaration, or empty when there is none
     */
    Optional<SourceType> declaration();
}
