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

import com.google.devtools.ksp.isDefault
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation
import java.util.Optional

/**
 * [SourceAnnotation] backed by a Kotlin [KSAnnotation].
 *
 * Only arguments written at the declaration site are reported as present.
 * KSP appends a synthesized argument for every member left to its default,
 * and `defaultArguments` lists the default of every member that declares one
 * whether or not it was written, so neither list answers "was this written".
 * The explicit set is the arguments KSP did not synthesize — without that, an
 * optional attribute would look either always written or never written, and
 * the "explicit versus defaulted" distinction the contract promises would be
 * lost.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspSourceAnnotation(private val annotation: KSAnnotation) : SourceAnnotation {

    private val explicitNames: Set<String> by lazy {
        annotation.arguments.filterNot { it.isDefault() }.mapNotNull { it.name?.asString() }.toSet()
    }

    override fun qualifiedName(): String =
        annotation.annotationType.resolve().declaration.qualifiedName?.asString() ?: ""

    override fun hasAttribute(attribute: String): Boolean = explicitNames.contains(attribute)

    override fun stringValue(attribute: String): Optional<String> =
        Optional.ofNullable(scalar(attribute)?.toString())

    override fun booleanValue(attribute: String): Optional<Boolean> =
        Optional.ofNullable(scalar(attribute) as? Boolean)

    override fun intValue(attribute: String): Optional<Int> =
        Optional.ofNullable((scalar(attribute) as? Number)?.toInt())

    override fun longValue(attribute: String): Optional<Long> =
        Optional.ofNullable((scalar(attribute) as? Number)?.toLong())

    override fun enumValue(attribute: String): Optional<String> =
        Optional.ofNullable(scalar(attribute)?.let(::enumSimpleName))

    override fun stringArrayValue(attribute: String): List<String> =
        values(attribute).map { it.toString() }

    override fun enumArrayValue(attribute: String): List<String> =
        values(attribute).map(::enumSimpleName)

    override fun intArrayValue(attribute: String): List<Int> =
        values(attribute).filterIsInstance<Number>().map { it.toInt() }

    override fun classValue(attribute: String): Optional<String> =
        Optional.ofNullable(scalar(attribute)?.let(::typeName))

    override fun classArrayValue(attribute: String): List<String> = values(attribute).map(::typeName)

    override fun annotationValue(attribute: String): Optional<SourceAnnotation> =
        Optional.ofNullable(scalar(attribute) as? KSAnnotation).map { KspSourceAnnotation(it) }

    override fun annotationArrayValue(attribute: String): List<SourceAnnotation> =
        values(attribute).filterIsInstance<KSAnnotation>().map { KspSourceAnnotation(it) }

    override fun metaAnnotations(): List<SourceAnnotation> {
        val declaration = annotation.annotationType.resolve().declaration
        if (declaration !is KSClassDeclaration) {
            return emptyList()
        }
        return declaration.annotations.map { KspSourceAnnotation(it) }.toList()
    }

    /**
     * Returns the raw argument value, collapsing a list to its first element so
     * a scalar read of an array attribute behaves as the contract specifies.
     */
    private fun scalar(attribute: String): Any? {
        val raw = raw(attribute) ?: return null
        if (raw is List<*>) {
            return raw.firstOrNull()
        }
        return raw
    }

    private fun values(attribute: String): List<Any> {
        val raw = raw(attribute) ?: return emptyList()
        if (raw is List<*>) {
            return raw.filterNotNull()
        }
        return listOf(raw)
    }

    private fun raw(attribute: String): Any? =
        annotation.arguments.firstOrNull { it.name?.asString() == attribute }?.value

    private fun enumSimpleName(value: Any): String {
        val rendered = qualifiedOf(value)
        return rendered.substringAfterLast('.')
    }

    private fun typeName(value: Any): String = qualifiedOf(value)

    private fun qualifiedOf(value: Any): String {
        if (value is KSType) {
            // A class-valued attribute is compared against JVM names by every consumer — the
            // "no parent" sentinel is `java.lang.Void`, which Kotlin spells `kotlin.Unit`.
            val declared = value.declaration.qualifiedName?.asString() ?: return value.toString()
            return KotlinTypeNames.jvmQualifiedName(declared)
        }
        return value.toString()
    }
}
