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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField.Component;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;

/**
 * Emits the {@code FTBusinessKeyLookupTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity declaring one or more
 * {@code @BusinessKey} record components.
 *
 * <p>
 * The overrides drive the {@code GET /<resource>/by-business-key/...}
 * lookup end to end: {@code getBusinessKeyCreateBody()} reuses the FT's
 * own valid save body, {@code businessKeyLookupTemplate()} produces one
 * {@code {segN}} URI variable per business-key component,
 * {@code businessKeyLookupValues()} supplies the canonical sample value of
 * each business-key field (matching the value the save body persists), and
 * {@code absentBusinessKeyLookupValues()} supplies value(s) no row carries.
 * The lookup only applies to an entity that also exposes {@code save}, so
 * the test can persist the row it then looks up.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BusinessKeyAccessMethods {

    /** The business-key lookup path prefix the generated controller exposes. */
    private static final String LOOKUP_PREFIX = "/by-business-key/";

    /** The URI-variable segment name prefix. */
    private static final String SEGMENT_VAR = "seg";

    /** Deterministic numeric sentinel used for a present numeric business-key field. */
    private static final int SAMPLE_NUMBER = 100;

    /** Numeric value guaranteed absent from the persisted row. */
    private static final int ABSENT_NUMBER = -1;

    /** A {@code String} business-key value no persisted row carries. */
    private static final String ABSENT_STRING = "absent-business-key";

    /** The integral boxed types whose save-body sample value ({@code 100}) the lookup mirrors. */
    private static final Set<TypeName> SUPPORTED_NUMERIC_TYPES
        = Set.of(ClassName.get(Integer.class), ClassName.get(Long.class), ClassName.get(Short.class));

    private BusinessKeyAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the business-key lookup suite applies: the entity
     * declares a business key, exposes the save endpoint the test uses to
     * persist the looked-up row, and every business-key component is a
     * type the save body actually writes with a value the lookup can
     * reproduce ({@code String} or an integral number). A business key on
     * a type the save body omits (e.g. a {@code UUID} or temporal) cannot
     * be looked up deterministically from the generated body, so the suite
     * is skipped and a hand-written test covers it.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return metadata.hasBusinessKey()
            && flags.writes().hasSave()
            && allComponentsReproducible(metadata.businessKey());
    }

    private static boolean allComponentsReproducible(final BusinessKeyField businessKey) {

        for (final Component component: businessKey.components()) {

            if (!isReproducible(component.type())) {

                return false;
            }
        }
        return true;
    }

    private static boolean isReproducible(final TypeName type) {

        final TypeName boxed = boxed(type);
        return boxed.equals(ClassName.get(String.class)) || SUPPORTED_NUMERIC_TYPES.contains(boxed);
    }

    /**
     * Returns whether every key property is one the generated save body writes with a value the lookup can
     * reproduce, which is what lets a suite of another transport read back the row it saved.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the entity declares a business key the suites can reproduce
     */
    static boolean reproducible(final EntityMetadata metadata) {

        return metadata.hasBusinessKey() && allComponentsReproducible(metadata.businessKey());
    }

    /**
     * Returns the key values the generated save body persists, or values no row carries, one per key property in
     * key order, as the text a command-line argument or a message carries them as.
     *
     * @param  metadata the entity metadata, whose key {@link #reproducible(EntityMetadata)} holds for
     * @param  absent   whether to return values no saved row carries
     * @return          the values, in key order
     */
    static List<String> sampleValues(final EntityMetadata metadata, final boolean absent) {

        final List<String> values = new ArrayList<>();

        for (final Component component: metadata.businessKey().components()) {

            if (boxed(component.type()).equals(ClassName.get(String.class))) {

                values.add(stringValue(component.fieldName(), absent));
            } else {

                values.add(String.valueOf(numericValue(absent)));
            }
        }
        return values;
    }

    /**
     * Returns the JSON object naming the key properties the generated save body persists, or values no saved row
     * carries: the payload of a lookup request over messaging.
     *
     * @param  metadata the entity metadata, whose key {@link #reproducible(EntityMetadata)} holds for
     * @param  absent   whether to return values no saved row carries
     * @return          the JSON object
     */
    static String keyPayload(final EntityMetadata metadata, final boolean absent) {

        final List<String> values = sampleValues(metadata, absent);
        final StringBuilder json = new StringBuilder("{");
        int index = 0;

        for (final Component component: metadata.businessKey().components()) {

            if (index > 0) {

                json.append(',');
            }
            json.append('"').append(component.fieldName()).append("\":");

            if (boxed(component.type()).equals(ClassName.get(String.class))) {

                json.append('"').append(values.get(index)).append('"');
            } else {

                json.append(values.get(index));
            }
            index++;
        }
        return json.append('}').toString();
    }

    /**
     * Adds the business-key lookup overrides when the suite applies;
     * otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final BusinessKeyField businessKey = metadata.businessKey();
        typeBuilder.addMethod(createBodyMethod());
        typeBuilder.addMethod(lookupTemplateMethod(businessKey));
        typeBuilder.addMethod(lookupValuesMethod("businessKeyLookupValues", businessKey, false));
        typeBuilder.addMethod(lookupValuesMethod("absentBusinessKeyLookupValues", businessKey, true));
    }

    private static MethodSpec createBodyMethod() {

        return MethodSpec.methodBuilder("getBusinessKeyCreateBody")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return getValidInputJson()")
            .build();
    }

    private static MethodSpec lookupTemplateMethod(final BusinessKeyField businessKey) {

        final StringBuilder template = new StringBuilder(LOOKUP_PREFIX);

        for (int index = 0; index < businessKey.components().size(); index++) {

            if (index > 0) {

                template.append('/');
            }
            template.append('{').append(SEGMENT_VAR).append(index).append('}');
        }
        return MethodSpec.methodBuilder("businessKeyLookupTemplate")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", template.toString())
            .build();
    }

    private static MethodSpec lookupValuesMethod(
        final String methodName, final BusinessKeyField businessKey, final boolean absent) {

        final CodeBlock.Builder values = CodeBlock.builder();
        boolean first = true;

        for (final Component component: businessKey.components()) {

            if (!first) {

                values.add(", ");
            }
            values.add(valueExpression(component, absent));
            first = false;
        }
        return MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC)
            .returns(Object[].class)
            .addStatement("return new $T[] {$L}", Object.class, values.build())
            .build();
    }

    private static CodeBlock valueExpression(final Component component, final boolean absent) {

        if (boxed(component.type()).equals(ClassName.get(String.class))) {

            return CodeBlock.of("$S", stringValue(component.fieldName(), absent));
        }
        return CodeBlock.of("$L", numericValue(absent));
    }

    private static String stringValue(final String fieldName, final boolean absent) {

        if (absent) {

            return ABSENT_STRING;
        }
        return SampleValues.forStringField(fieldName);
    }

    private static int numericValue(final boolean absent) {

        if (absent) {

            return ABSENT_NUMBER;
        }
        return SAMPLE_NUMBER;
    }

    private static TypeName boxed(final TypeName type) {

        if (type.isPrimitive()) {

            return type.box();
        }
        return type;
    }
}
