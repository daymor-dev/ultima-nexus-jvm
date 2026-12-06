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

import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.ParameterizedTypeName
import com.squareup.javapoet.TypeName
import dev.daymor.ultimanexus.jvm.processor.source.SourceType
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef
import java.util.Optional

/**
 * [SourceTypeRef] backed by a resolved Kotlin [KSType].
 *
 * The type is resolved once at construction: KSP's `resolve()` is documented as
 * expensive because it locates the declaration, so resolving lazily per accessor
 * would repeat that cost for every question asked about one property.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspSourceTypeRef(private val type: KSType) : SourceTypeRef {

    override fun typeName(): TypeName {
        val declared = type.declaration.qualifiedName?.asString() ?: return TypeName.OBJECT
        KotlinTypeNames.jvmTypeNameOrNull(declared, type.isMarkedNullable)?.let { mapped ->
            return withArguments(mapped)
        }
        return withArguments(ClassName.get(type.declaration.packageName.asString(), simpleNames()))
    }

    override fun qualifiedName(): String {
        val declared = type.declaration.qualifiedName?.asString() ?: return "java.lang.Object"
        return KotlinTypeNames.jvmQualifiedName(declared)
    }

    override fun typeArguments(): List<SourceTypeRef> =
        type.arguments.mapNotNull { it.type?.resolve() }.map { KspSourceTypeRef(it) }

    override fun declaration(): Optional<SourceType> {
        val declaration = type.declaration
        if (declaration !is KSClassDeclaration) {
            return Optional.empty()
        }
        return Optional.of(KspSourceType(declaration))
    }

    /**
     * Applies the use site's type arguments, leaving a raw type untouched.
     */
    private fun withArguments(base: TypeName): TypeName {
        if (base !is ClassName || type.arguments.isEmpty()) {
            return base
        }
        val arguments = type.arguments.mapNotNull { it.type?.resolve() }.map { KspSourceTypeRef(it).typeName() }
        if (arguments.size != type.arguments.size) {
            return base
        }
        return ParameterizedTypeName.get(base, *arguments.map { it.box() }.toTypedArray())
    }

    /**
     * Returns the nested-class name path, so a type declared inside another is
     * named the way Java refers to it.
     */
    private fun simpleNames(): String {
        val declaration = type.declaration
        val names = generateSequence(declaration) { it.parentDeclaration }
            .filterIsInstance<KSClassDeclaration>()
            .map { it.simpleName.asString() }
            .toList()
            .reversed()
        return names.joinToString("$")
    }
}
