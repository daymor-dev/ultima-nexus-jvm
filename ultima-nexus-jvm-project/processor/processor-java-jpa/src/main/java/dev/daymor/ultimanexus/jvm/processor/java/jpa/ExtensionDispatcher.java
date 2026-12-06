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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;

/**
 * Thin wrapper around {@link EntityGenerationExtensions} that
 * dispatches SPI hooks during entity generation.
 *
 * <p>
 * Bundling the dispatch logic in a dedicated helper keeps
 * {@link EntityClassGenerator} decoupled from the SPI types so the
 * generator stays within PMD's coupling thresholds. With an empty
 * registry every method is a no-op, so callers that do not supply
 * an SPI registry get exactly the same generated entity as before
 * the SPI existed.
 * </p>
 *
 * {@snippet :
 *
 * ExtensionDispatcher dispatcher = new ExtensionDispatcher(extensions, context);
 *
 * dispatcher.dispatchClassAnnotations(typeBuilder);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ExtensionDispatcher {

    /** The backing registry. */
    private final EntityGenerationExtensions extensions;

    /** The shared generation context. */
    private final EntityGenerationContext context;

    private ExtensionDispatcher(final EntityGenerationExtensions extensions, final EntityGenerationContext context) {

        this.extensions = extensions;
        this.context = context;
    }

    /**
     * Creates a dispatcher bound to an empty extension registry —
     * every hook becomes a no-op. Useful for call sites where the
     * SPI has not yet been threaded through.
     *
     * @param  generatorConfig the opaque generator-config payload
     * @return                 the dispatcher
     */
    public static ExtensionDispatcher empty(final Object generatorConfig) {

        return forGenerator(EntityGenerationExtensions.empty(), generatorConfig);
    }

    /**
     * Creates a dispatcher bound to the given registry with a
     * context carrying the given opaque generator-config payload
     * and no processing environment. This is the default factory
     * used by generators that have a registry but no processing
     * environment in hand.
     *
     * @param  extensions      the extension registry
     * @param  generatorConfig the opaque generator-config payload
     * @return                 a new dispatcher
     */
    public static
        ExtensionDispatcher forGenerator(final EntityGenerationExtensions extensions, final Object generatorConfig) {

        return new ExtensionDispatcher(extensions, new EntityGenerationContext(generatorConfig));
    }

    /**
     * Dispatches {@link EntityGenerationExtension#contributeClassAnnotations}
     * to every registered extension.
     *
     * @param typeBuilder the entity's JavaPoet type builder
     */
    void dispatchClassAnnotations(final TypeSpec.Builder typeBuilder) {

        extensions.forEach(ext -> ext.contributeClassAnnotations(typeBuilder, context));
    }

    /**
     * Dispatches {@link EntityGenerationExtension#contributeIdField}
     * to every registered extension.
     *
     * @param fieldBuilder the id-field JavaPoet builder
     * @param idType       the resolved id type
     */
    void dispatchIdField(final FieldSpec.Builder fieldBuilder, final TypeName idType) {

        extensions.forEach(ext -> ext.contributeIdField(fieldBuilder, idType, context));
    }

    /**
     * Dispatches {@link EntityGenerationExtension#contributeScalarField}
     * to every registered extension.
     *
     * @param fieldBuilder the scalar-field JavaPoet builder
     * @param property     the property descriptor
     */
    void dispatchScalarField(final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property) {

        extensions.forEach(ext -> ext.contributeScalarField(fieldBuilder, property, context));
    }

    /**
     * Returns whether any registered extension considers the given
     * annotation to mark its field as a virtual / read-only column
     * (for example Hibernate {@code @Formula}). Consumed by the JPA
     * scalar-field builder to skip column / embedded / enum
     * inferences that would be invalid on a virtual column.
     *
     * @param  spec the annotation spec under inspection
     * @return      {@code true} when at least one extension suppresses
     *              inference for this annotation
     */
    boolean suppressesScalarInference(final AnnotationSpec spec) {

        return extensions.anyMatch(ext -> ext.suppressesScalarInference(spec));
    }

    /**
     * Dispatches {@link EntityGenerationExtension#contributeRelationshipField}
     * to every registered extension.
     *
     * @param fieldBuilder the relationship-field JavaPoet builder
     * @param property     the relationship property descriptor
     */
    void dispatchRelationshipField(final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property) {

        extensions.forEach(ext -> ext.contributeRelationshipField(fieldBuilder, property, context));
    }

    /**
     * Collects and flattens every extension's
     * {@link EntityGenerationExtension#contributeSpecialFields}
     * contribution into a single aggregate. Extensions iterate in
     * {@link EntityGenerationExtensions} registry order so output is
     * deterministic.
     *
     * @return the merged contribution — never {@code null}
     */
    SpecialFieldsContribution collectSpecialFields() {

        if (extensions.isEmpty()) {

            return SpecialFieldsContribution.NONE;
        }
        final List<FieldSpec> fields = new ArrayList<>();
        final List<MethodSpec> getters = new ArrayList<>();
        final List<PropertyDescriptor> builderProperties = new ArrayList<>();
        final List<ClassName> entityListeners = new ArrayList<>();
        extensions.forEach(ext -> {

            final SpecialFieldsContribution contribution = ext.contributeSpecialFields(context);

            if (contribution.isEmpty()) {

                return;
            }
            fields.addAll(contribution.fields());
            getters.addAll(contribution.getters());
            builderProperties.addAll(contribution.builderProperties());
            entityListeners.addAll(contribution.entityListeners());
        });
        return new SpecialFieldsContribution(fields, getters, builderProperties, entityListeners);
    }

    /**
     * Applies the fields of an already-collected contribution to the
     * entity builder. Getters are applied separately by
     * {@link #applySpecialGetters} so callers can interleave them
     * with the id getter and property getters.
     *
     * @param typeBuilder  the entity's JavaPoet type builder
     * @param contribution the aggregate obtained from
     *                     {@link #collectSpecialFields()}
     */
    static void applySpecialFields(final TypeSpec.Builder typeBuilder, final SpecialFieldsContribution contribution) {

        for (final FieldSpec field: contribution.fields()) {

            typeBuilder.addField(field);
        }
    }

    /**
     * Applies the getters of an already-collected contribution to
     * the entity builder. Kept separate from
     * {@link #applySpecialFields} so the getters land at the
     * correct position in the generated source (after the
     * {@code addSpecialGetters} method, matching the pre-SPI
     * emission order).
     *
     * @param typeBuilder  the entity's JavaPoet type builder
     * @param contribution the aggregate obtained from
     *                     {@link #collectSpecialFields()}
     */
    static void applySpecialGetters(final TypeSpec.Builder typeBuilder, final SpecialFieldsContribution contribution) {

        for (final MethodSpec getter: contribution.getters()) {

            typeBuilder.addMethod(getter);
        }
    }
}
