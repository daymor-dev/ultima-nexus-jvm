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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

/**
 * Describes a user-supplied custom base type that the
 * generated class should extend or implement, along with any
 * extra Spring dependencies the base type needs.
 *
 * {@snippet :
 *
 * BaseTypeInfo none = BaseTypeInfo.NONE;
 *
 * BaseTypeInfo iface = new BaseTypeInfo(ClassName.get("com.example", "Auditable"), true, List.of());
 * }
 *
 * @param  type         the base type class name, or
 *                      {@code null} if none
 * @param  isInterface  whether the base type is an interface
 *                      (implemented) rather than a class
 *                      (extended)
 * @param  dependencies extra Spring dependencies required by
 *                      the base type (defensive copy)
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record BaseTypeInfo(@Nullable ClassName type, boolean isInterface, List<CustomDependency> dependencies) {

    /** No custom base type. */
    public static final BaseTypeInfo NONE = new BaseTypeInfo(null, false, List.of());

    /**
     * Creates a base-type info with a defensive copy of the
     * dependencies list.
     *
     * @param type         the base type class name, or null
     * @param isInterface  whether the base is an interface
     * @param dependencies the extra dependencies
     */
    public BaseTypeInfo {

        dependencies = List.copyOf(dependencies);
    }

    /**
     * Returns whether a custom base type is set.
     *
     * @return {@code true} when {@code type} is non-null
     */
    public boolean hasBaseType() {

        return type != null;
    }
}
