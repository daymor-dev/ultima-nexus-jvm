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

import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.squareup.javapoet.AnnotationSpec
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.CodeBlock
import java.util.function.Predicate

/**
 * Copies the annotations written on a Kotlin declaration into emittable specs.
 *
 * Only arguments the author wrote are copied. Kotlin applies defaults at the
 * use site, so emitting the defaulted ones would turn a value the user never
 * chose into one pinned in generated Java, where a later change to the
 * annotation's default would no longer reach them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal object KspAnnotationSpecs {

    /**
     * Copies the carriers' annotations, dropping the excluded packages.
     *
     * @param carriers   the declarations that may hold annotations
     * @param propagated decides whether an annotation is copied
     */
    fun copy(carriers: List<KSAnnotated>, propagated: Predicate<String>): List<AnnotationSpec> {
        val specs = LinkedHashMap<String, AnnotationSpec>()
        for (carrier in carriers) {
            for (annotation in carrier.annotations) {
                val qualifiedName = qualifiedNameOf(annotation) ?: continue
                if (specs.containsKey(qualifiedName) || !propagated.test(qualifiedName)) {
                    continue
                }
                specs[qualifiedName] = toSpec(annotation, qualifiedName)
            }
        }
        return specs.values.toList()
    }

    private fun toSpec(annotation: KSAnnotation, qualifiedName: String): AnnotationSpec {
        val builder = AnnotationSpec.builder(ClassName.bestGuess(qualifiedName))
        val defaults = annotation.defaultArguments.mapNotNull { it.name?.asString() }.toSet()

        for (argument in annotation.arguments) {
            val name = argument.name?.asString() ?: continue
            if (defaults.contains(name)) {
                continue
            }
            when (val value = argument.value) {
                null -> continue
                is List<*> -> value.forEach { element ->
                    literal(element)?.let { builder.addMember(name, it) }
                }
                else -> literal(value)?.let { builder.addMember(name, it) }
            }
        }
        return builder.build()
    }

    private fun literal(value: Any?): CodeBlock? = when (value) {
        null -> null
        is String -> CodeBlock.of("\$S", value)
        is Boolean, is Int, is Long, is Short, is Byte, is Double, is Float -> CodeBlock.of("\$L", value)
        is Char -> CodeBlock.of("'\$L'", value)
        is KSType -> CodeBlock.of("\$T.class", ClassName.bestGuess(qualifiedNameOf(value)))
        is KSClassDeclaration -> CodeBlock.of("\$T.class", ClassName.bestGuess(value.qualifiedName!!.asString()))
        is KSAnnotation -> qualifiedNameOf(value)?.let { CodeBlock.of("\$L", toSpec(value, it)) }
        else -> enumConstant(value)
    }

    private fun enumConstant(value: Any): CodeBlock? {
        val declaration = (value as? KSType)?.declaration as? KSClassDeclaration ?: return null
        val owner = declaration.qualifiedName?.asString() ?: return null
        return CodeBlock.of("\$T.\$L", ClassName.bestGuess(owner), value.toString())
    }

    private fun qualifiedNameOf(type: KSType): String =
        type.declaration.qualifiedName?.asString() ?: type.declaration.simpleName.asString()

    private fun qualifiedNameOf(annotation: KSAnnotation): String? =
        annotation.annotationType.resolve().declaration.qualifiedName?.asString()
}
