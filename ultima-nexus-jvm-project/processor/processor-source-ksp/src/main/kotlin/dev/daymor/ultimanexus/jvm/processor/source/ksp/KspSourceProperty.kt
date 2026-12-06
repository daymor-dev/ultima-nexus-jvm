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
import com.google.devtools.ksp.symbol.KSType
import com.squareup.javapoet.AnnotationSpec
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef
import java.util.Optional
import java.util.function.Predicate

/**
 * [SourceProperty] backed by a Kotlin constructor parameter or property.
 *
 * Nullability comes from the TYPE, not from an annotation: Kotlin encodes it in
 * the type system (`UUID?`), so asking the type is both the direct answer and
 * the only reliable one. The Java backend answers the same question from a
 * `@Nullable` annotation, and neither leaks past this contract.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspSourceProperty(
    private val name: String,
    private val type: KSType,
    private val annotated: List<KSAnnotated>,
) : SourceProperty {

    /**
     * The declaration nodes this property was read from — a constructor
     * parameter, the property it backs, or both. Exposed so the environment can
     * attach a diagnostic or read a doc comment at the right declaration.
     */
    val nodes: List<KSAnnotated> get() = annotated

    override fun simpleName(): String = name

    override fun annotations(): List<SourceAnnotation> = KspAnnotationLookup.declared(annotated)

    override fun annotation(qualifiedName: String): Optional<SourceAnnotation> =
        KspAnnotationLookup.find(annotated, qualifiedName)

    override fun annotationSpecs(propagated: Predicate<String>): List<AnnotationSpec> =
        KspAnnotationSpecs.copy(annotated, propagated)

    override fun type(): SourceTypeRef = KspSourceTypeRef(type)

    override fun isNullable(): Boolean = type.isMarkedNullable

    override fun isTransient(): Boolean =
        annotations().any { it.qualifiedName().substringAfterLast('.') == "Transient" }
}
