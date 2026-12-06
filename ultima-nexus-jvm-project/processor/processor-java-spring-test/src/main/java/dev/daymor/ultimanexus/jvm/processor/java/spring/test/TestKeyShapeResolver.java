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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.IdTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves every id-shape view the test generator needs for an entity:
 * the multi-component composite key, the single-component strongly-typed
 * id, the persistence-layer {@code @EmbeddedId} shape, and the derived
 * {@link IdTypeInfo} (stack id type, persistence id type, user-supplied
 * flag).
 *
 * <p>
 * The three id-shape views are distinct because the wire shape and the
 * persistence shape diverge for a strongly-typed id:
 * </p>
 * <ul>
 * <li><strong>Composite key</strong> — a multi-component
 * {@code @CompositeKey} serializes as a nested JSON object
 * ({@code "id":{...}}); the functional emitter builds the nested body
 * and the delimiter-joined path from it.</li>
 * <li><strong>Strongly-typed key</strong> — a single-component
 * {@code @Id(stronglyTyped = true)} (or single-component record id) maps
 * to an {@code @Embeddable} record that serializes flat
 * ({@code "id":"<uuid>"}) under every DTO topology; the functional
 * emitter builds the flat body and path from it.</li>
 * <li><strong>Persistence key</strong> — the JPA entity's
 * {@code @EmbeddedId} construction shape (the composite key when present,
 * otherwise the strongly-typed embeddable); the data builder and
 * repository integration test use it to construct the entity.</li>
 * </ul>
 *
 * {@snippet :
 *
 * TestKeyShapeResolver.IdShape shape = TestKeyShapeResolver.resolveIdShape(typeElement, env, sourceKind);
 *
 * if (shape != null) {
 *
 *     IdTypeInfo idTypeInfo = shape.idTypeInfo();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TestClassWithoutTestCases")
final class TestKeyShapeResolver {

    /** FQN of the {@code Identifiable} contract. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The id field name. */
    private static final String ID_FIELD = "id";

    /** The generated composite-key class suffix ({@code {Entity}Id}). */
    private static final String COMPOSITE_KEY_SUFFIX = "Id";

    /** The framework {@code @CompositeKey} annotation simple name. */
    private static final String COMPOSITE_KEY_SIMPLE_NAME = "CompositeKey";

    /** FQN of the {@code @GenerateDto} annotation. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** FQN of the {@code @GenerateApplication} annotation. */
    private static final String APPLICATION_ANNOTATION_FQN
        = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** The {@code @GenerateDto(mode = ...)} attribute name. */
    private static final String DTO_MODE_ATTR = "mode";

    /** The {@code GenerateDtoMode.NONE} constant name. */
    private static final String DTO_MODE_NONE = "NONE";

    private TestKeyShapeResolver() {

        // Not instantiable
    }

    /**
     * Resolves the multi-component composite-key shape, or {@code null}
     * when the entity has a single-column identifier.
     *
     * @param  typeElement the entity type element
     * @param  env         the source environment
     * @return             the composite-key shape, or {@code null}
     */
    static @Nullable
        CompositeKeyTestInfo resolveCompositeKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        final List<CompositeKeyTestInfo.Component> components = compositeKeyComponents(typeElement);

        if (components.isEmpty()) {

            return null;
        }
        final ClassName idType
            = ClassName.get(typeElement.packageName(), typeElement.simpleName() + COMPOSITE_KEY_SUFFIX);
        return new CompositeKeyTestInfo(idType, components);
    }

    /**
     * Resolves the single-component strongly-typed id shape, or
     * {@code null} when the entity does not use a strongly-typed id.
     *
     * @param  typeElement the entity type element
     * @param  env         the source environment
     * @return             the strongly-typed id shape, or {@code null}
     */
    static @Nullable
        CompositeKeyTestInfo resolveStronglyTypedKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        return StronglyTypedTestKeyResolver.resolve(typeElement, env);
    }

    /**
     * Resolves the persistence-layer {@code @EmbeddedId} shape (the
     * composite key when present, otherwise the strongly-typed
     * embeddable), or {@code null} for a plain scalar id.
     *
     * @param  typeElement the entity type element
     * @param  env         the source environment
     * @return             the persistence embedded-key shape, or
     *                     {@code null}
     */
    static @Nullable
        CompositeKeyTestInfo resolvePersistenceKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        final CompositeKeyTestInfo composite = resolveCompositeKeyInfo(typeElement, env);

        if (composite != null) {

            return composite;
        }
        return StronglyTypedTestKeyResolver.resolve(typeElement, env);
    }

    /**
     * Resolves the three id-shape views the per-suite emitters consume,
     * routed by DTO topology.
     *
     * <p>
     * A multi-component composite key always serializes as a nested JSON
     * object. A single-component strongly-typed id is the embeddable on
     * the wire only under the {@code NONE} topology (the entity is the
     * wire shape), where it also serializes as a nested {@code {"value":
     * ...}} object — so under {@code NONE} it is routed through the
     * composite (nested) slot. Under {@code SPLIT} / {@code SINGLE} the
     * DTOs carry the flat user-facing type, so it is routed through the
     * strongly-typed (flat) slot. The persistence slot always carries the
     * entity's {@code @EmbeddedId} construction shape.
     * </p>
     *
     * @param  typeElement the entity type element
     * @param  env         the source environment
     * @return             the bundled id-shape views
     */
    static KeyShapes resolveKeyShapes(final SourceType typeElement, final SourceEnvironment env) {

        final CompositeKeyTestInfo composite = resolveCompositeKeyInfo(typeElement, env);
        final CompositeKeyTestInfo stronglyTyped = resolveStronglyTypedKeyInfo(typeElement, env);
        final CompositeKeyTestInfo persistence = resolvePersistenceKeyInfo(typeElement, env);

        if (composite != null || stronglyTyped == null) {

            return new KeyShapes(composite, null, persistence);
        }

        if (isNoneTopology(typeElement)) {

            return new KeyShapes(stronglyTyped, null, persistence);
        }
        return new KeyShapes(null, stronglyTyped, persistence);
    }

    private static boolean isNoneTopology(final SourceType typeElement) {

        if (!typeElement.hasAnnotation(GENERATE_DTO_FQN)) {

            // No @GenerateDto: a top-level @GenerateStack defaults to SPLIT,
            // while an entity under @GenerateApplication defaults to NONE.
            return isUnderApplication(typeElement);
        }
        return typeElement.annotation(GENERATE_DTO_FQN)
            .flatMap(dto -> dto.enumValue(DTO_MODE_ATTR))
            .filter(DTO_MODE_NONE::equals)
            .isPresent();
    }

    private static boolean isUnderApplication(final SourceType typeElement) {

        Optional<SourceType> enclosing = typeElement.enclosingType();

        while (enclosing.isPresent()) {

            if (enclosing.get().hasAnnotation(APPLICATION_ANNOTATION_FQN)) {

                return true;
            }
            enclosing = enclosing.get().enclosingType();
        }
        return false;
    }

    /**
     * Resolves the derived id-type view — the stack id type, the
     * persistence id type, the user-supplied flag, and the set of fields
     * the property extractor must exclude — or {@code null} when the id
     * type cannot be resolved.
     *
     * @param  typeElement the entity type element
     * @param  env         the source environment
     * @param  sourceKind  the entity source kind
     * @return             the resolved id shape, or {@code null}
     */
    static @Nullable
        IdShape resolveIdShape(final SourceType typeElement, final SourceEnvironment env, final SourceKind sourceKind) {

        final CompositeKeyTestInfo compositeKey = resolveCompositeKeyInfo(typeElement, env);
        final ClassName stronglyTypedPersistence = StronglyTypedTestKeyResolver.persistenceType(typeElement, env);
        final TypeName resolvedIdType;
        final Set<String> excludedFields;

        if (compositeKey != null) {

            resolvedIdType = compositeKey.idType();
            excludedFields = excludedCompositeFields(compositeKeyComponents(typeElement));
        } else if (stronglyTypedPersistence != null) {

            resolvedIdType = stronglyTypedPersistence;
            excludedFields = Set.of(ID_FIELD);
        } else {

            resolvedIdType = SourceAnnotations.resolveIdType(typeElement, IDENTIFIABLE_FQN, ID_FIELD);
            excludedFields = Set.of(ID_FIELD);
        }

        if (resolvedIdType == null) {

            return null;
        }
        final TypeName boxedIdType;

        if (resolvedIdType.isPrimitive()) {

            boxedIdType = resolvedIdType.box();
        } else {

            boxedIdType = resolvedIdType;
        }
        final TypeName persistenceIdType;
        final boolean userSupplied;

        if (stronglyTypedPersistence == null) {

            persistenceIdType = boxedIdType;
            userSupplied = compositeKey != null;
        } else {

            persistenceIdType = stronglyTypedPersistence;
            userSupplied = true;
        }
        return new IdShape(new IdTypeInfo(resolvedIdType, boxedIdType, userSupplied, persistenceIdType),
            excludedFields);
    }

    private static List<CompositeKeyTestInfo.Component> compositeKeyComponents(final SourceType typeElement) {

        final List<CompositeKeyTestInfo.Component> components = new ArrayList<>();

        for (final SourceProperty property: typeElement.properties()) {

            if (hasAnnotation(property, COMPOSITE_KEY_SIMPLE_NAME)) {

                components.add(new CompositeKeyTestInfo.Component(property.simpleName(), property.type().typeName()));
            }
        }
        return components;
    }

    private static Set<String> excludedCompositeFields(final List<CompositeKeyTestInfo.Component> components) {

        final Set<String> names = new LinkedHashSet<>();
        names.add(ID_FIELD);

        for (final CompositeKeyTestInfo.Component component: components) {

            names.add(component.fieldName());
        }
        return Set.copyOf(names);
    }

    private static boolean hasAnnotation(final SourceProperty property, final String simpleName) {

        // Matched by simple name: the annotation is user-declared, so its package is not fixed.
        for (final SourceAnnotation annotation: property.annotations()) {

            final String qualifiedName = annotation.qualifiedName();

            if (simpleName.equals(qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1))) {

                return true;
            }
        }
        return false;
    }

    /**
     * The three id-shape views the per-suite emitters consume.
     *
     * @param compositeKey     the multi-component composite key (nested
     *                         wire body), or {@code null}
     * @param stronglyTypedKey the single-component strongly-typed id (flat
     *                         wire body), or {@code null}
     * @param persistenceKey   the persistence-layer {@code @EmbeddedId}
     *                         construction shape, or {@code null}
     */
    record KeyShapes(
        @Nullable CompositeKeyTestInfo compositeKey, @Nullable CompositeKeyTestInfo stronglyTypedKey,
        @Nullable CompositeKeyTestInfo persistenceKey) {}

    /**
     * The derived id-type view for the test metadata.
     *
     * @param idTypeInfo     the resolved id-type info (stack type,
     *                       persistence type, user-supplied flag)
     * @param excludedFields the fields the property extractor must skip
     */
    record IdShape(IdTypeInfo idTypeInfo, Set<String> excludedFields) {

        /**
         * Defensively copies the excluded-fields set.
         *
         * @param idTypeInfo     the resolved id-type info
         * @param excludedFields the excluded-field names
         */
        IdShape {

            excludedFields = Set.copyOf(excludedFields);
        }
    }
}
