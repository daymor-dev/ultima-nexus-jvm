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

package dev.daymor.ultimanexus.jvm.processor.common;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Classifies the source kind of a type element being processed by
 * an annotation processor.
 *
 * <p>
 * Use the {@link #resolve(TypeElement)} factory method to determine
 * whether a type element is an interface, abstract class,
 * concrete class, or record.
 * </p>
 *
 * {@snippet :
 * SourceKind kind = SourceKind.resolve(sourceType);
 *
 * switch (kind) {
 *
 *     case INTERFACE -> handleInterface(typeElement);
 *     case ABSTRACT_CLASS -> handleAbstractClass(typeElement);
 *     case CONCRETE_CLASS -> handleConcreteClass(typeElement);
 *     case RECORD -> handleRecord(typeElement);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum SourceKind {

    /**
     * The annotated type is an interface.
     */
    INTERFACE,

    /**
     * The annotated type is an abstract class.
     */
    ABSTRACT_CLASS,

    /**
     * The annotated type is a concrete class.
     */
    CONCRETE_CLASS,

    /**
     * The annotated type is a record.
     */
    RECORD;

    /**
     * Resolves the source kind of the given declaration.
     *
     * {@snippet :
     * SourceType sourceType = ...;
     * SourceKind kind = SourceKind.resolve(sourceType);
     * }
     *
     * @param  sourceType the declaration to classify
     * @return            the resolved source kind
     */
    public static SourceKind resolve(final SourceType sourceType) {

        return switch (sourceType.shape()) {

            case INTERFACE -> INTERFACE;
            case ABSTRACT_CLASS -> ABSTRACT_CLASS;
            case RECORD -> RECORD;
            default -> CONCRETE_CLASS;
        };
    }
}
