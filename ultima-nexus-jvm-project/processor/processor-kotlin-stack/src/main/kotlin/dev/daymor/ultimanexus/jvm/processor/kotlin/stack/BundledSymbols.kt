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


package dev.daymor.ultimanexus.jvm.processor.kotlin.stack

import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Finds the declarations a generation trigger applies to, whether written on them directly or
 * carried by a bundling annotation — the framework's own, such as `@CrudApi`, or one the
 * application declares in its own package.
 *
 * Asking the resolver for one annotation finds only the direct uses, because a bundle carries the
 * trigger rather than the declaration doing so. The framework's bundles are read from its
 * annotation package; an application's are learned from the new declarations that use them, since
 * no fixed package scan can name them. Each candidate is confirmed through [SourceTriggerBundles],
 * so a bundle composed of another bundle resolves too.
 *
 * One instance serves a processor for the whole run: the bundles it has learned outlive the round,
 * because a declaration deferred to the next round is offered again only through the annotation it
 * was found by, and its file is no longer new there.
 *
 * ```kotlin
 * bundledSymbols.annotatedWith(resolver, environment, "dev.daymor.ultimanexus.jvm.annotation.GenerateStack")
 * ```
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class BundledSymbols {

    /** The bundles learned so far, per trigger, in first-use order. */
    private val bundlesByTrigger = mutableMapOf<String, MutableSet<String>>()

    /**
     * Returns the class declarations the trigger applies to in this round, without duplicates.
     *
     * @param resolver    the round's resolver
     * @param environment the round's source environment, used to enumerate the framework's bundles
     * @param triggerFqn  the fully qualified name of the trigger annotation
     */
    fun annotatedWith(
        resolver: Resolver,
        environment: SourceEnvironment,
        triggerFqn: String,
    ): List<KSClassDeclaration> {
        val applicationBundles = bundlesByTrigger.getOrPut(triggerFqn) { linkedSetOf() }
        newClassDeclarations(resolver).forEach { declaration ->
            SourceTriggerBundles.bundlesOn(KspSourceType(declaration), triggerFqn)
                .forEach { bundle -> applicationBundles.add(bundle.qualifiedName()) }
        }
        val frameworkBundles = SourceTriggerBundles.carrying(environment, triggerFqn)
        val candidates = listOf(triggerFqn) + frameworkBundles + applicationBundles
        val found = LinkedHashMap<String, KSClassDeclaration>()

        for (annotationFqn in candidates.distinct()) {
            resolver.getSymbolsWithAnnotation(annotationFqn)
                .filterIsInstance<KSClassDeclaration>()
                .filter { declaration -> SourceTriggerBundles.carries(KspSourceType(declaration), triggerFqn) }
                .forEach { declaration ->
                    found.putIfAbsent(declaration.qualifiedName?.asString() ?: declaration.simpleName.asString(),
                        declaration)
                }
        }
        return found.values.toList()
    }

    companion object {

        /**
         * Every class declaration of this round's new files, nested ones included.
         *
         * @param resolver the round's resolver
         */
        fun newClassDeclarations(resolver: Resolver): Sequence<KSClassDeclaration> =
            classDeclarationsIn(resolver.getNewFiles().flatMap { file -> file.declarations })

        private fun classDeclarationsIn(declarations: Sequence<KSDeclaration>): Sequence<KSClassDeclaration> =
            declarations.filterIsInstance<KSClassDeclaration>()
                .flatMap { declaration -> sequenceOf(declaration) + classDeclarationsIn(declaration.declarations) }
    }
}
