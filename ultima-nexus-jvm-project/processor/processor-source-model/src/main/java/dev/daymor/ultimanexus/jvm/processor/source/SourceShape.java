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

/**
 * The declaration shape of a source type, independent of source language.
 *
 * <p>
 * A Kotlin {@code data class} reports {@link #RECORD}: it is the Kotlin
 * equivalent of a Java record for the framework's purposes — an immutable
 * carrier whose constructor parameters are its properties — and every
 * generation decision keyed on "is this a record" applies to it unchanged.
 * </p>
 *
 * {@snippet :
 *
 * if (type.shape() == SourceShape.RECORD) {
 *
 *     readViaComponentAccessors(type);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum SourceShape {

    /** An interface declaration. */
    INTERFACE,

    /** An abstract class declaration. */
    ABSTRACT_CLASS,

    /** A concrete, instantiable class declaration. */
    CONCRETE_CLASS,

    /** A Java record or a Kotlin {@code data class}. */
    RECORD,

    /** An enum declaration. */
    ENUM
}
