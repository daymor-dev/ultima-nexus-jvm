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

import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement

/**
 * Finds the symbol-processing declaration behind a neutral source element.
 *
 * A diagnostic is attached to that declaration, and a generated file is tied
 * to the file declaring it for incremental builds; both the environment and
 * its output need the same lookup.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspDeclarations(private val resolver: Resolver) {

    /**
     * The declaration an element stands for, or `null` when it is not one
     * this backend created.
     */
    fun nodeOf(element: SourceElement): KSDeclaration? = when (element) {
        is KspSourceType -> declarationOf(element)
        is KspSourceProperty -> element.nodes.filterIsInstance<KSDeclaration>().firstOrNull()
        else -> null
    }

    /**
     * The file declaring an element, or `null` when it has none this backend
     * can name.
     */
    fun sourceFileOf(element: SourceElement): KSFile? =
        (element as? KspSourceType)?.let { declarationOf(it)?.containingFile }

    private fun declarationOf(type: KspSourceType) =
        resolver.getClassDeclarationByName(resolver.getKSNameFromString(type.qualifiedName()))
}
