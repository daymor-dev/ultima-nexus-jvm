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

import com.google.devtools.ksp.isAbstract
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Origin
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.Modifier
import com.squareup.javapoet.AnnotationSpec
import com.squareup.javapoet.ClassName
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape
import dev.daymor.ultimanexus.jvm.processor.source.SourceType
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef
import java.util.Optional
import java.util.function.Predicate

/**
 * [SourceType] backed by a Kotlin [KSClassDeclaration].
 *
 * A `data class` reports [SourceShape.RECORD]: it is Kotlin's immutable
 * carrier whose primary-constructor parameters are its state, which is exactly
 * what the framework means by a record. Every generation decision already keyed
 * on "is this a record" therefore applies to Kotlin input unchanged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceType(private val declaration: KSClassDeclaration) : SourceType {

    override fun simpleName(): String = declaration.simpleName.asString()

    // A Kotlin built-in is a compiler fiction over a JVM type, and every consumer classifies by the
    // JVM name (`java.lang.String`, not `kotlin.String`). Reporting the Kotlin name here would make
    // a plain scalar look like a user-declared type, and the generators would treat it as embeddable.
    override fun qualifiedName(): String =
        KotlinTypeNames.jvmQualifiedName(declaration.qualifiedName?.asString() ?: simpleName())

    override fun packageName(): String = declaration.packageName.asString()

    override fun className(): ClassName {
        val names = generateSequence(declaration) { it.parentDeclaration as? KSClassDeclaration }
            .map { it.simpleName.asString() }
            .toList()
            .reversed()
        return ClassName.get(packageName(), names.first(), *names.drop(1).toTypedArray())
    }

    override fun shape(): SourceShape = when {
        declaration.classKind == ClassKind.INTERFACE -> SourceShape.INTERFACE
        declaration.classKind == ClassKind.ENUM_CLASS -> SourceShape.ENUM
        declaration.isAbstract() -> SourceShape.ABSTRACT_CLASS
        declaration.modifiers.contains(Modifier.DATA) -> SourceShape.RECORD
        else -> SourceShape.CONCRETE_CLASS
    }

    /**
     * Returns the type's state, in declaration order.
     *
     * Primary-constructor parameters are authoritative when present: they carry
     * the declared order a generated constructor, builder, and column ordering
     * all follow. Body properties are the fallback for a class that declares no
     * primary constructor.
     *
     * Inherited properties are included, which is what makes an interface report
     * the state it declares — the peer of reading a Java interface's accessors.
     */
    override fun properties(): List<SourceProperty> {
        val bodyProperties = declaration.getAllProperties().associateBy { it.simpleName.asString() }
        val constructorParameters = declaration.primaryConstructor?.parameters.orEmpty()

        if (constructorParameters.isNotEmpty()) {
            return constructorParameters.mapNotNull { parameter ->
                val name = parameter.name?.asString() ?: return@mapNotNull null
                val carriers = listOfNotNull(parameter, bodyProperties[name])
                KspSourceProperty(name, parameter.type.resolve(), carriers)
            }
        }
        return bodyProperties.values.map { property ->
            KspSourceProperty(property.simpleName.asString(), property.type.resolve(), listOf(property))
        }
    }

    // KSP2 always materialises a data class's synthesized `componentN()` and `copy()` members, which
    // KSP1 omitted. They are compiler artefacts rather than anything the author declared, so a
    // consumer reading "the methods this type declares" must not see them — otherwise every data
    // class would look like it declares N business actions.
    override fun methods(): List<SourceMethod> =
        declaration.getDeclaredFunctions()
            .filterNot { it.isConstructor() || it.origin == Origin.SYNTHETIC }
            .map { KspSourceMethod(it) }
            .toList()

    override fun interfaces(): List<SourceTypeRef> = superTypesOf(ClassKind.INTERFACE)

    override fun superclass(): Optional<SourceTypeRef> = Optional.ofNullable(superTypesOf(ClassKind.CLASS).firstOrNull())

    override fun enclosingType(): Optional<SourceType> {
        val parent = declaration.parentDeclaration
        if (parent !is KSClassDeclaration) {
            return Optional.empty()
        }
        return Optional.of(KspSourceType(parent))
    }

    override fun nestedTypes(): List<SourceType> =
        declaration.declarations.filterIsInstance<KSClassDeclaration>().map { KspSourceType(it) }.toList()

    override fun typeParameterNames(): List<String> =
        declaration.typeParameters.map { it.name.asString() }

    override fun enumConstantNames(): List<String> =
        declaration.declarations
            .filterIsInstance<KSClassDeclaration>()
            .filter { it.classKind == ClassKind.ENUM_ENTRY }
            .map { it.simpleName.asString() }
            .toList()

    override fun annotations(): List<SourceAnnotation> = KspAnnotationLookup.declared(listOf(declaration))

    override fun annotation(qualifiedName: String): Optional<SourceAnnotation> =
        KspAnnotationLookup.find(listOf(declaration), qualifiedName)

    override fun annotationSpecs(propagated: Predicate<String>): List<AnnotationSpec> =
        KspAnnotationSpecs.copy(listOf(declaration), propagated)

    private fun superTypesOf(kind: ClassKind): List<SourceTypeRef> =
        declaration.superTypes
            .map { it.resolve() }
            .filter { resolved ->
                val superDeclaration = resolved.declaration
                superDeclaration is KSClassDeclaration
                    && superDeclaration.classKind == kind
                    && superDeclaration.qualifiedName?.asString() != "kotlin.Any"
            }
            .map { KspSourceTypeRef(it) }
            .toList()
}

private fun KSClassDeclaration.getDeclaredFunctions(): Sequence<KSFunctionDeclaration> =
    declarations.filterIsInstance<KSFunctionDeclaration>()

private fun KSFunctionDeclaration.isConstructor(): Boolean = simpleName.asString() == "<init>"
