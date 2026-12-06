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

package dev.daymor.ultimanexus.jvm.processor.source.ksp

import com.squareup.javapoet.ArrayTypeName
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.TypeName

/**
 * Maps Kotlin types onto the JVM types the generators emit.
 *
 * Kotlin's built-in types are compiler fictions over JVM types: `kotlin.Int`
 * is `int`, `kotlin.String` is `java.lang.String`, and `kotlin.collections.List`
 * is `java.util.List`. Generated Java must name the JVM type, so every Kotlin
 * name is translated here rather than leaking into a generator.
 *
 * A nullable Kotlin primitive (`Int?`) maps to the BOXED form, because a JVM
 * primitive cannot hold null — getting this wrong would emit an entity field
 * that silently cannot represent an absent value.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal object KotlinTypeNames {

    private val PRIMITIVES: Map<String, TypeName> = mapOf(
        "kotlin.Int" to TypeName.INT,
        "kotlin.Long" to TypeName.LONG,
        "kotlin.Short" to TypeName.SHORT,
        "kotlin.Byte" to TypeName.BYTE,
        "kotlin.Double" to TypeName.DOUBLE,
        "kotlin.Float" to TypeName.FLOAT,
        "kotlin.Boolean" to TypeName.BOOLEAN,
        "kotlin.Char" to TypeName.CHAR,
    )

    private val SCALARS: Map<String, String> = mapOf(
        "kotlin.String" to "java.lang.String",
        "kotlin.CharSequence" to "java.lang.CharSequence",
        "kotlin.Number" to "java.lang.Number",
        "kotlin.Any" to "java.lang.Object",
        "kotlin.Unit" to "java.lang.Void",
        "kotlin.Nothing" to "java.lang.Void",
        "kotlin.Comparable" to "java.lang.Comparable",
        "kotlin.Enum" to "java.lang.Enum",
        "kotlin.Throwable" to "java.lang.Throwable",
    )

    // The JVM name a Kotlin primitive classifies as. `jvmTypeNameOrNull` emits the unboxed
    // TypeName for the field itself; this map answers the separate question of which JDK type the
    // declaration IS, which is what callers classifying a property as scalar-or-embeddable ask.
    private val BOXED_PRIMITIVES: Map<String, String> = mapOf(
        "kotlin.Int" to "java.lang.Integer",
        "kotlin.Long" to "java.lang.Long",
        "kotlin.Short" to "java.lang.Short",
        "kotlin.Byte" to "java.lang.Byte",
        "kotlin.Double" to "java.lang.Double",
        "kotlin.Float" to "java.lang.Float",
        "kotlin.Boolean" to "java.lang.Boolean",
        "kotlin.Char" to "java.lang.Character",
    )

    private val COLLECTIONS: Map<String, String> = mapOf(
        "kotlin.collections.List" to "java.util.List",
        "kotlin.collections.MutableList" to "java.util.List",
        "kotlin.collections.Set" to "java.util.Set",
        "kotlin.collections.MutableSet" to "java.util.Set",
        "kotlin.collections.Map" to "java.util.Map",
        "kotlin.collections.MutableMap" to "java.util.Map",
        "kotlin.collections.Collection" to "java.util.Collection",
        "kotlin.collections.MutableCollection" to "java.util.Collection",
        "kotlin.collections.Iterable" to "java.lang.Iterable",
    )

    private val ARRAYS: Map<String, TypeName> = mapOf(
        "kotlin.IntArray" to ArrayTypeName.of(TypeName.INT),
        "kotlin.LongArray" to ArrayTypeName.of(TypeName.LONG),
        "kotlin.ShortArray" to ArrayTypeName.of(TypeName.SHORT),
        "kotlin.ByteArray" to ArrayTypeName.of(TypeName.BYTE),
        "kotlin.DoubleArray" to ArrayTypeName.of(TypeName.DOUBLE),
        "kotlin.FloatArray" to ArrayTypeName.of(TypeName.FLOAT),
        "kotlin.BooleanArray" to ArrayTypeName.of(TypeName.BOOLEAN),
        "kotlin.CharArray" to ArrayTypeName.of(TypeName.CHAR),
    )

    /**
     * Returns the JVM type name for a Kotlin qualified name, or `null` when the
     * name is not a Kotlin built-in and should be used as written.
     *
     * @param qualifiedName the Kotlin type's qualified name
     * @param nullable      whether the use site marked the type nullable
     */
    fun jvmTypeNameOrNull(qualifiedName: String, nullable: Boolean): TypeName? {
        PRIMITIVES[qualifiedName]?.let { primitive ->
            return if (nullable) primitive.box() else primitive
        }
        ARRAYS[qualifiedName]?.let { return it }
        SCALARS[qualifiedName]?.let { return className(it) }
        COLLECTIONS[qualifiedName]?.let { return className(it) }
        return null
    }

    /**
     * Returns the JVM qualified name for a Kotlin qualified name, or the name
     * itself when it is not a Kotlin built-in.
     *
     * @param qualifiedName the Kotlin type's qualified name
     */
    fun jvmQualifiedName(qualifiedName: String): String =
        SCALARS[qualifiedName]
            ?: COLLECTIONS[qualifiedName]
            ?: BOXED_PRIMITIVES[qualifiedName]
            ?: qualifiedName

    private fun className(qualified: String): ClassName =
        ClassName.get(qualified.substringBeforeLast('.'), qualified.substringAfterLast('.'))
}
