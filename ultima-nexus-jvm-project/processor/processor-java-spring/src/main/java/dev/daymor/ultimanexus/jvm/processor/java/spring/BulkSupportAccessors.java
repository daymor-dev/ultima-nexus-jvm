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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

/**
 * Emits the collaborator accessors a generated controller, servlet or reactive,
 * exposes to the framework's bulk controller interfaces.
 *
 * <p>
 * Every bulk surface reads its runtime limits, {@code Prefer:}-header
 * parser, safety validator and response encoder through these accessors.
 * {@code getBulkProperties()} applies the entity's own
 * {@code @Bulk} safety overrides on top of the application-wide
 * properties when the entity declares any.
 * </p>
 *
 * {@snippet :
 *
 * BulkSupportAccessors.addTo(builder, bulkConfig);
 * // public BulkProperties getBulkProperties() { return bulkProperties; }
 * // public BulkPreferHeaderParser getBulkPreferHeaderParser() { return bulkPreferHeaderParser; }
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerClassGenerator
 * @since  0.9.0
 */
public final class BulkSupportAccessors {

    /** {@code getBulkProperties()} entity-override return template. */
    private static final String OVERRIDES_TEMPLATE = "return $N.withEntityOverrides($L, $L, $T.$L, $T.$L)";

    /** Field-getter return template. */
    private static final String RETURN_FIELD = "return $N";

    /** Field / constructor-param name for the resolved bulk runtime properties. */
    private static final String BULK_PROPERTIES_FIELD = "bulkProperties";

    /** Field / constructor-param name for the bulk {@code Prefer:}-header parser. */
    private static final String PREFER_PARSER_FIELD = "bulkPreferHeaderParser";

    /** Field / constructor-param name for the bulk-safety validator. */
    private static final String BULK_SAFETY_VALIDATOR_FIELD = "bulkSafetyValidator";

    /** Field / constructor-param name for the bulk-response encoder. */
    private static final String BULK_RESPONSE_ENCODER_FIELD = "bulkResponseEncoder";

    private BulkSupportAccessors() {

        // Not instantiable
    }

    /**
     * Adds the bulk-properties, {@code Prefer:}-parser, safety-validator
     * and response-encoder accessors.
     *
     * @param builder    the generated controller's class builder.
     * @param bulkConfig the entity's resolved bulk configuration.
     */
    public static void addTo(final TypeSpec.Builder builder, final BulkConfig bulkConfig) {

        builder.addMethod(propertiesGetter(bulkConfig));
        builder.addMethod(
            fieldGetter("getBulkPreferHeaderParser", SpringClassNames.BULK_PREFER_HEADER_PARSER, PREFER_PARSER_FIELD));
        builder.addMethod(
            fieldGetter("getBulkSafetyValidator", SpringClassNames.BULK_SAFETY_VALIDATOR, BULK_SAFETY_VALIDATOR_FIELD));
        builder.addMethod(
            fieldGetter("getBulkResponseEncoder", SpringClassNames.BULK_RESPONSE_ENCODER, BULK_RESPONSE_ENCODER_FIELD));
    }

    /**
     * Returns an {@code @Override public} accessor returning the named
     * injected field.
     *
     * @param  methodName the accessor name.
     * @param  returnType the accessor return type.
     * @param  fieldName  the injected field it returns.
     * @return            the accessor method.
     */
    static MethodSpec fieldGetter(final String methodName, final ClassName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, fieldName)
            .build();
    }

    private static MethodSpec propertiesGetter(final BulkConfig bulkConfig) {

        final MethodSpec.Builder getter = MethodSpec.methodBuilder("getBulkProperties")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringClassNames.BULK_PROPERTIES);

        if (bulkConfig.hasSafetyOverrides()) {

            final BulkSafetyPolicies safety = bulkConfig.safety();
            getter.addStatement(OVERRIDES_TEMPLATE, BULK_PROPERTIES_FIELD, bulkConfig.maxItemsPerRequest(),
                bulkConfig.maxAffectedRows(), SpringClassNames.BULK_SAFETY, safety.filterRequired().name(),
                SpringClassNames.BULK_SAFETY, safety.idempotencyRequired().name());
        } else {

            getter.addStatement(RETURN_FIELD, BULK_PROPERTIES_FIELD);
        }
        return getter.build();
    }
}
