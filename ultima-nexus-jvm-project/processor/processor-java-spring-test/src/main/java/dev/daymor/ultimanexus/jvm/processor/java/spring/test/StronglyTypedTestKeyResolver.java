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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the single-component embeddable shape of a strongly-typed
 * identifier ({@code @Id(stronglyTyped = true)} or a single-component
 * record id type) for the test processor.
 *
 * <p>
 * From the generated tests' perspective a strongly-typed id is a
 * single-component {@code @EmbeddedId} — identical in shape to a
 * composite key — so it is modelled as a one-element
 * {@link CompositeKeyTestInfo} whose {@code idType} is the generated
 * {@code {Entity}IdEmbeddable}. The test-data builder, repository IT,
 * and FT emitters then reuse the composite-key path unchanged.
 * </p>
 *
 * {@snippet :
 *
 * CompositeKeyTestInfo shape = StronglyTypedTestKeyResolver.resolve(typeElement, env);
 *
 * if (shape != null) {
 *
 *     // single-component @EmbeddedId
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StronglyTypedTestKeyResolver {

    /** The generated strongly-typed-id embeddable suffix ({@code {Entity}IdEmbeddable}). */
    private static final String EMBEDDABLE_SUFFIX = "IdEmbeddable";

    /** FQN of the {@code Identifiable} contract. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The conventional id field name. */
    private static final String ID_FIELD = "id";

    /** The fully qualified name of the framework {@code @Id} annotation. */
    private static final String ID_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Id";

    /** The {@code @Id(stronglyTyped = ...)} attribute name. */
    private static final String STRONGLY_TYPED_ATTR = "stronglyTyped";

    /** The inner component field name of an explicit strongly-typed-id embeddable. */
    private static final String INNER_FIELD = "value";

    private StronglyTypedTestKeyResolver() {

        // Not instantiable
    }

    /**
     * Resolves the strongly-typed embeddable shape, or {@code null}
     * when the entity uses a plain scalar id.
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @return             the strongly-typed embeddable shape, or
     *                     {@code null}
     */
    static @Nullable CompositeKeyTestInfo resolve(final SourceType typeElement, final SourceEnvironment env) {

        final CompositeKeyTestInfo.Component component = component(typeElement, env);

        if (component == null) {

            return null;
        }
        return new CompositeKeyTestInfo(embeddableType(typeElement), List.of(component));
    }

    /**
     * Returns the generated {@code {Entity}IdEmbeddable} type for a
     * strongly-typed id (used as the repository / persistence id type even
     * when the wire shape is the flat user-facing type), or {@code null}
     * when the entity does not use a strongly-typed id.
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @return             the embeddable id type, or {@code null}
     */
    static @Nullable ClassName persistenceType(final SourceType typeElement, final SourceEnvironment env) {

        if (component(typeElement, env) == null) {

            return null;
        }
        return embeddableType(typeElement);
    }

    private static ClassName embeddableType(final SourceType typeElement) {

        return ClassName.get(typeElement.packageName(), typeElement.simpleName() + EMBEDDABLE_SUFFIX);
    }

    private static
        CompositeKeyTestInfo.@Nullable Component component(final SourceType typeElement, final SourceEnvironment env) {

        final TypeName idType = SourceAnnotations.resolveIdType(typeElement, IDENTIFIABLE_FQN, ID_FIELD);

        if (idType == null) {

            return null;
        }

        if (typeElement.annotation(ID_ANNOTATION_FQN)
            .flatMap(id -> id.booleanValue(STRONGLY_TYPED_ATTR))
            .orElse(Boolean.FALSE)) {

            return new CompositeKeyTestInfo.Component(INNER_FIELD, idType);
        }
        return userRecordComponent(idType, env);
    }

    private static CompositeKeyTestInfo.@Nullable Component userRecordComponent(
        final TypeName idType, final SourceEnvironment env) {

        if (!(idType instanceof final ClassName className)) {

            return null;
        }
        final Optional<SourceType> record = env.findType(className.canonicalName());

        if (record.isEmpty() || record.get().properties().size() != 1) {

            return null;
        }
        final SourceProperty inner = record.get().properties().get(0);
        return new CompositeKeyTestInfo.Component(inner.simpleName(), inner.type().typeName());
    }
}
