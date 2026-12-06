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
import dev.daymor.ultimanexus.jvm.processor.source.MetaAnnotationScope
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation
import java.util.Optional

/**
 * Resolves annotations on Kotlin declarations, following meta-annotations.
 *
 * A declaration is looked up across several carriers: a `data class` property
 * is both a constructor parameter and a property, and an annotation written
 * once may be attached to either depending on its use-site target, so both are
 * consulted before concluding it is absent.
 *
 * The walk descends into every annotation outside the language platform,
 * matching the Java backend, so an application's own bundle — declared in its
 * own package and meta-annotated with framework annotations — resolves exactly
 * like a framework bundle. Each annotation is visited once, so a composition
 * cycle terminates.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal object KspAnnotationLookup {

    /**
     * Returns every annotation written directly on any of the carriers.
     *
     * @param carriers the declarations that may hold the annotation
     */
    fun declared(carriers: List<KSAnnotated>): List<SourceAnnotation> {
        val seen = mutableSetOf<String>()
        val collected = mutableListOf<SourceAnnotation>()
        for (carrier in carriers) {
            for (annotation in carrier.annotations) {
                val wrapped = KspSourceAnnotation(annotation)
                if (seen.add(wrapped.qualifiedName())) {
                    collected.add(wrapped)
                }
            }
        }
        return collected
    }

    /**
     * Finds an annotation by qualified name, following meta-annotations.
     *
     * @param carriers      the declarations that may hold the annotation
     * @param qualifiedName the annotation's fully qualified name
     */
    fun find(carriers: List<KSAnnotated>, qualifiedName: String): Optional<SourceAnnotation> {
        val direct = declared(carriers).firstOrNull { it.qualifiedName() == qualifiedName }
        if (direct != null) {
            return Optional.of(direct)
        }
        return Optional.ofNullable(findMeta(declared(carriers), qualifiedName, mutableSetOf()))
    }

    private fun findMeta(
        annotations: List<SourceAnnotation>,
        targetFqn: String,
        visited: MutableSet<String>,
    ): SourceAnnotation? {
        for (annotation in annotations) {
            val name = annotation.qualifiedName()
            if (!MetaAnnotationScope.composes(name) || !visited.add(name)) {
                continue
            }
            val metas = annotation.metaAnnotations()
            metas.firstOrNull { it.qualifiedName() == targetFqn }?.let { return it }
            findMeta(metas, targetFqn, visited)?.let { return it }
        }
        return null
    }
}
