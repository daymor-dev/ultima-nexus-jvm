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

import com.google.devtools.ksp.getVisibility
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Visibility
import com.squareup.javapoet.AnnotationSpec
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef
import java.util.Optional
import java.util.function.Predicate

/**
 * [SourceMethod] backed by a Kotlin [KSFunctionDeclaration].
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspSourceMethod(private val function: KSFunctionDeclaration) : SourceMethod {

    override fun simpleName(): String = function.simpleName.asString()

    override fun annotations(): List<SourceAnnotation> = KspAnnotationLookup.declared(listOf(function))

    override fun annotation(qualifiedName: String): Optional<SourceAnnotation> =
        KspAnnotationLookup.find(listOf(function), qualifiedName)

    override fun returnType(): SourceTypeRef {
        val resolved = function.returnType?.resolve()
        if (resolved == null) {
            return KspUnitTypeRef
        }
        return KspSourceTypeRef(resolved)
    }

    override fun parameters(): List<SourceProperty> =
        function.parameters.mapNotNull { parameter ->
            val name = parameter.name?.asString() ?: return@mapNotNull null
            KspSourceProperty(name, parameter.type.resolve(), listOf(parameter))
        }

    override fun isAbstract(): Boolean = function.isAbstract

    override fun isStatic(): Boolean = function.modifiers.contains(Modifier.JAVA_STATIC)

    /**
     * Kotlin declarations are public unless marked otherwise, so absence of a
     * restricting modifier is the public case — the inverse of Java, where
     * `public` must be written.
     */
    override fun isPublic(): Boolean =
        function.getVisibility() == Visibility.PUBLIC

    override fun annotationSpecs(propagated: Predicate<String>): List<AnnotationSpec> =
        KspAnnotationSpecs.copy(listOf(function), propagated)

    /** Exposes the declaration so a diagnostic can point at the written method. */
    internal fun declaration(): KSFunctionDeclaration = function
}
