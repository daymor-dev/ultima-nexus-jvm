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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Predicate;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code getValidInputJson()} / {@code getValidUpdateInputJson(String)}
 * template-method bodies used by the generated {@code {Entity}FT}.
 *
 * <p>
 * The save body lists every writable top-level scalar (string,
 * numeric, boolean) with a constraint-satisfying sample value. The
 * update body does the same, and — only when the request type is the
 * entity itself (a SAME / NONE / SINGLE DTO topology) — additionally
 * injects the path id under the framework's {@code Identifiable}
 * {@code id} JSON key so the full-update (PUT) id-must-match-path
 * contract holds; a SPLIT or custom request DTO has no id, so none is
 * injected. Relationship and value-object-grouped properties are
 * skipped because they are not writable top-level scalars. A write-gated
 * {@code @RestrictedField} property stays in the body: the suite's
 * request client holds every role such a field admits, so the happy path
 * is a caller authorised for the whole row. Only
 * {@link #unprivilegedBodyObject(EntityMetadata)} — for a caller holding
 * none of those roles — leaves it out. Types the generator cannot sample safely
 * (enums, temporals) are skipped too and rely on being nullable on the
 * request shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class FtRequestBodyEmitter {

    /** The empty JSON object literal — an entity with no writable top-level scalar beyond its id. */
    static final String EMPTY_JSON_OBJECT = "{}";

    /** The {@code Identifiable} id JSON field name. */
    private static final String ID_FIELD = "id";

    /** Method-parameter name carrying the target-entity id path segment. */
    private static final String ID_PATH_PARAM = "idPath";

    /** Local-variable name holding the composite id path split into its components. */
    private static final String ID_PARTS_VAR = "idParts";

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_L = "return $L";

    /** The generated helper naming stored parents in a request body. */
    private static final String PARENT_REFERENCES_METHOD = "withStoredParentReferences";

    /** JSON fragment separating a quoted field name from its quoted string value. */
    private static final String QUOTED_FIELD_VALUE_SEPARATOR = "\":\"";

    private FtRequestBodyEmitter() {

        // Not instantiable
    }

    /**
     * Emits {@code getValidInputJson()} — a JSON object of every
     * writable top-level scalar on the entity with a
     * constraint-satisfying sample value.
     *
     * <p>
     * A composite-key entity carries its caller-supplied identity in the
     * body too: the nested {@code "id":{...}} object the
     * {@code Identifiable} contract reads from the request, with the same
     * canonical component values the test-data builder persists, so the
     * POST round-trips through the generated
     * {@code Converter<String, {Entity}Id>}.
     * </p>
     *
     * @param  metadata             the entity metadata
     * @param  compositeKey         the embedded-key shape when the wire id is
     *                              an {@code @EmbeddedId} object, or
     *                              {@code null} for a flat id
     * @param  flatStronglyTypedKey the single-component strongly-typed shape
     *                              when the wire id is the flat inner value,
     *                              or {@code null}
     * @return                      the method
     */
    static MethodSpec validInputJsonMethod(
        final EntityMetadata metadata, @Nullable final CompositeKeyTestInfo compositeKey,
        @Nullable final CompositeKeyTestInfo flatStronglyTypedKey) {

        return MethodSpec.methodBuilder("getValidInputJson")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_L,
                withParentReferences(metadata,
                    CodeBlock.of("$S", bodyObject(metadata, compositeKey, flatStronglyTypedKey))))
            .build();
    }

    private static String bodyObject(
        final EntityMetadata metadata, @Nullable final CompositeKeyTestInfo compositeKey,
        @Nullable final CompositeKeyTestInfo flatStronglyTypedKey) {

        final String scalars = bodyObject(metadata, false);

        if (compositeKey != null) {

            return mergeIdFragment(CompositeKeyTestSupport.nestedIdJsonFragment(compositeKey), scalars);
        }

        // A strongly-typed id is client-supplied, so the create request
        // carries it flat ("id":<value>) under every topology — including
        // SPLIT, whose request DTO includes the id for a client-supplied
        // strongly-typed entity (it cannot be server-allocated).
        if (flatStronglyTypedKey != null) {

            return mergeIdFragment(CompositeKeyTestSupport.flatIdJsonFragment(flatStronglyTypedKey), scalars);
        }
        return scalars;
    }

    /**
     * Builds a JSON object literal of every writable top-level scalar
     * on the entity. When {@code includeId} is {@code true} the entity
     * {@code id} field is sampled too (SAME-mode update, where the
     * request type is the entity); otherwise it is omitted (save, or an
     * update whose request DTO has no id).
     *
     * @param  metadata  the entity metadata
     * @param  includeId whether to sample the {@code id} field
     * @return           the JSON object literal
     */
    static String bodyObject(final EntityMetadata metadata, final boolean includeId) {

        return bodyObject(metadata, includeId, property -> true, Map.of());
    }

    private static String bodyObject(
        final EntityMetadata metadata, final boolean includeId, final Predicate<PropertyDescriptor> callerMaySupply,
        final Map<String, String> overrides) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final StringBuilder json = new StringBuilder("{");
        boolean first = true;

        for (final PropertyDescriptor property: metadata.properties()) {

            if ((!includeId && ID_FIELD.equals(property.fieldName())) || !callerMaySupply.test(property)) {

                continue;
            }
            final String override = overrides.get(property.fieldName());
            final String fragment;

            if (override == null) {

                fragment = bodyFragment(property, ownership, metadata);
            } else {

                fragment = jsonMember(property.fieldName(), override);
            }

            if (fragment == null) {

                continue;
            }

            if (!first) {

                json.append(',');
            }
            json.append(fragment);
            first = false;
        }
        return json.append('}').toString();
    }

    /**
     * Builds the create body a caller holding none of the entity's
     * {@code @RestrictedField} write roles may send: every writable
     * top-level scalar except the write-gated ones, whose value the server
     * would refuse with {@code 403} — so a test asserting a different
     * refusal is not answered by that one instead.
     *
     * @param  metadata the entity metadata
     * @return          the JSON object literal, without the id
     */
    static String unprivilegedBodyObject(final EntityMetadata metadata) {

        return unprivilegedBodyObject(metadata, Map.of());
    }

    /**
     * Builds the create body a caller holding none of the entity's write roles
     * may send (see {@link #unprivilegedBodyObject(EntityMetadata)}), with the
     * named fields carrying the given JSON values instead of their samples.
     *
     * @param  metadata  the entity metadata
     * @param  overrides the JSON value literal per overridden field name
     * @return           the JSON object literal, without the id
     */
    static String unprivilegedBodyObject(final EntityMetadata metadata, final Map<String, String> overrides) {

        return bodyObject(metadata, false, property -> !EmitterFields.isWriteRestricted(property), overrides);
    }

    /**
     * Builds the create body of every writable top-level scalar except
     * {@code omitted}, so a test can prove the field is required.
     *
     * @param  metadata the entity metadata
     * @param  omitted  the field left out of the body
     * @return          the JSON object literal
     */
    static String bodyObjectWithout(final EntityMetadata metadata, final String omitted) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final StringJoiner json = new StringJoiner(",", "{", "}");

        for (final PropertyDescriptor property: metadata.properties()) {

            final String fragment = bodyFragment(property, ownership, metadata);

            if (fragment != null && !ID_FIELD.equals(property.fieldName()) && !omitted.equals(property.fieldName())) {

                json.add(fragment);
            }
        }
        return json.toString();
    }

    /**
     * Builds the create body of every writable top-level scalar, with the
     * named fields carrying the given JSON values instead of their samples.
     *
     * <p>
     * An override is written even for a field the sampler skips (an enum, for
     * instance), because the caller knows a value the store accepts; the id is
     * never written.
     * </p>
     *
     * @param  metadata  the entity metadata
     * @param  overrides the JSON value literal per overridden field name
     * @return           the JSON object literal
     */
    static String bodyObjectWith(final EntityMetadata metadata, final Map<String, String> overrides) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final StringJoiner json = new StringJoiner(",", "{", "}");

        for (final PropertyDescriptor property: metadata.properties()) {

            final String name = property.fieldName();
            final String override = overrides.get(name);
            final String fragment;

            if (override == null) {

                fragment = bodyFragment(property, ownership, metadata);
            } else {

                fragment = jsonMember(name, override);
            }

            if (fragment != null && !ID_FIELD.equals(name)) {

                json.add(fragment);
            }
        }
        return json.toString();
    }

    private static String jsonMember(final String name, final String jsonValue) {

        return '"' + name + "\":" + jsonValue;
    }

    private static String mergeIdFragment(final String idFragment, final String scalars) {

        if (EMPTY_JSON_OBJECT.equals(scalars)) {

            return '{' + idFragment + '}';
        }
        return "{" + idFragment + ',' + scalars.substring(1);
    }

    /**
     * Emits {@code getValidUpdateInputJson(String idPath)} — a JSON
     * object that carries the path id under the {@code id} key plus
     * every other writable top-level scalar, satisfying the PUT
     * id-must-match-path contract.
     *
     * <p>
     * A composite-key entity carries the nested {@code "id":{...}} object
     * (the canonical components the persisted row holds) rather than the
     * {@code idPath} string, since the embedded id is a structured value;
     * the {@code idPath} the caller persisted already encodes those same
     * canonical components.
     * </p>
     *
     * @param  metadata     the entity metadata
     * @param  compositeKey the composite-key shape when the entity has an
     *                      {@code @EmbeddedId}, or {@code null} for a
     *                      single-column id
     * @return              the method
     */
    static MethodSpec validUpdateInputJsonMethod(
        final EntityMetadata metadata, @Nullable final CompositeKeyTestInfo compositeKey) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("getValidUpdateInputJson")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addParameter(String.class, ID_PATH_PARAM, Modifier.FINAL);

        if (compositeKey != null) {

            return compositeUpdateBodyMethod(method, metadata, compositeKey);
        }

        if (!metadata.naming().dtoTypology().isSame()) {

            return method
                .addStatement(RETURN_L, withParentReferences(metadata, CodeBlock.of("$S", bodyObject(metadata, false))))
                .build();
        }

        return method
            .addStatement(RETURN_L,
                withParentReferences(metadata,
                    CodeBlock.of("$S + idPath + $S", idBodyPrefix(), idBodySuffix(metadata))))
            .build();
    }

    /**
     * Routes a body through the test's parent-reference helper when the
     * entity has required references: a create or replacement without them
     * is refused by the store, so each body names a stored parent.
     *
     * @param  metadata the entity metadata.
     * @param  body     the body expression.
     * @return          the body expression, referencing stored parents where it must.
     */
    private static CodeBlock withParentReferences(final EntityMetadata metadata, final CodeBlock body) {

        if (!RequiredParents.apply(metadata)) {

            return OwnedParentAccessMethods.named(metadata, body);
        }
        return CodeBlock.of("$N($L)", PARENT_REFERENCES_METHOD, body);
    }

    /**
     * Returns the helper appending a reference to a freshly stored parent, one
     * per required reference, to a JSON object body.
     *
     * @param  metadata the entity metadata.
     * @return          the helper.
     */
    static MethodSpec parentReferencesMethod(final EntityMetadata metadata) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(PARENT_REFERENCES_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(String.class)
            .addParameter(String.class, "json", Modifier.FINAL)
            .addStatement("final $T body = new $T(json.substring(0, json.length() - 1))", StringBuilder.class,
                StringBuilder.class);

        for (final PropertyDescriptor parent: RequiredParents.of(metadata)) {

            method.addStatement(
                "body.append(body.length() == 1 ? $S : $S).append($S).append($T.stored(emf).getId())" + ".append($S)",
                "", ",", '"' + parent.fieldName() + "\":{\"id\":\"", RequiredParents.builderOf(parent), "\"}");
        }
        return method.addStatement("return body.append('}').toString()").build();
    }

    /**
     * Emits the composite-key {@code getValidUpdateInputJson} body, which
     * reconstructs the nested {@code "id":{...}} object from the
     * {@code idPath} URI segment (split on the delimiter) so the body id
     * always matches the path id — including the not-found path, whose id
     * is deliberately absent. The non-key scalars carry their standard
     * sampled values.
     *
     * @param  method       the method builder
     * @param  metadata     the entity metadata
     * @param  compositeKey the composite-key shape
     * @return              the completed method
     */
    private static MethodSpec compositeUpdateBodyMethod(
        final MethodSpec.Builder method, final EntityMetadata metadata, final CompositeKeyTestInfo compositeKey) {

        final String scalars = bodyObject(metadata, false);
        final String scalarSuffix;

        if (EMPTY_JSON_OBJECT.equals(scalars)) {

            scalarSuffix = "}";
        } else {

            scalarSuffix = ',' + scalars.substring(1);
        }
        method.addStatement("final $T[] $L = $L.split($S, -1)", String.class, ID_PARTS_VAR, ID_PATH_PARAM,
            CompositeKeyTestSupport.PATH_DELIMITER);
        return method
            .addStatement("return $S + $L + $S", "{",
                CompositeKeyTestSupport.nestedIdJsonFromParts(compositeKey, ID_PARTS_VAR), scalarSuffix)
            .build();
    }

    /**
     * Returns the literal opening an id-bearing JSON object up to (and
     * including) the {@code id} value's opening quote. The caller
     * concatenates the runtime id then the id-body suffix.
     *
     * @return the id-body prefix literal
     */
    static String idBodyPrefix() {

        return "{\"" + ID_FIELD + QUOTED_FIELD_VALUE_SEPARATOR;
    }

    /**
     * Returns the literal closing an id-bearing JSON object after the
     * {@code id} value's closing quote — every other writable top-level
     * scalar as {@code ,"field":value} fragments, then the closing
     * brace. Used with {@link #idBodyPrefix()} to build a full-update
     * item whose id is supplied at runtime.
     *
     * @param  metadata the entity metadata
     * @return          the id-body suffix literal
     */
    static String idBodySuffix(final EntityMetadata metadata) {

        return idBodySuffix(metadata, Map.of());
    }

    /**
     * Returns the id-body suffix (see {@link #idBodySuffix(EntityMetadata)})
     * with the named fields carrying the given JSON values instead of their
     * samples, so that several items of one bulk body can each carry a value
     * of their own.
     *
     * @param  metadata  the entity metadata
     * @param  overrides the JSON value literal per overridden field name
     * @return           the id-body suffix literal
     */
    static String idBodySuffix(final EntityMetadata metadata, final Map<String, String> overrides) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final StringBuilder suffix = new StringBuilder("\"");

        for (final PropertyDescriptor property: metadata.properties()) {

            final String name = property.fieldName();

            if (ID_FIELD.equals(name)) {

                continue;
            }
            final String override = overrides.get(name);
            final String fragment;

            if (override == null) {

                fragment = bodyFragment(property, ownership, metadata);
            } else {

                fragment = jsonMember(name, override);
            }

            if (fragment != null) {

                suffix.append(',').append(fragment);
            }
        }
        return suffix.append('}').toString();
    }

    /**
     * Returns the {@code "field":value} JSON fragment for a writable
     * body scalar, or {@code null} when the property is not a writable
     * top-level scalar the generator can sample.
     *
     * <p>
     * The owner of an {@code @OwnedBy} entity is seeded with the subject the suite
     * authenticates as rather than a sampled value, because a row written under one
     * identity and read back under another is narrowed away — and an empty result is
     * what a correct narrowing and a broken suite look like alike.
     * </p>
     *
     * @param  property  the property descriptor
     * @param  ownership how the suite authenticates on this entity
     * @param  metadata  the entity the body is for
     * @return           the JSON fragment, or {@code null} to skip
     */
    private static @Nullable String bodyFragment(
        final PropertyDescriptor property, final OwnershipTestPlan ownership, final EntityMetadata metadata) {

        if (!EmitterFields.isWritableBodyScalar(metadata, property)) {

            return null;
        }

        final String value = ownedOrSampledValue(property, ownership, metadata.propertyCatalog());

        if (value == null) {

            return null;
        }
        return jsonMember(property.fieldName(), value);
    }

    private static @Nullable String ownedOrSampledValue(
        final PropertyDescriptor property, final OwnershipTestPlan ownership, final PropertyCatalog catalog) {

        if (ownership.ownsField(property.fieldName())) {

            return '"' + ownership.subject() + '"';
        }
        return FtSampleValue.jsonValue(property, catalog);
    }
}
