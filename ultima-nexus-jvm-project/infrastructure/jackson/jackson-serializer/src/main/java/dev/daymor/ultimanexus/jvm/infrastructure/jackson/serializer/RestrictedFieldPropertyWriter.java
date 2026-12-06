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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import java.util.function.BiFunction;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.BeanPropertyWriter;

import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosure;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;

/**
 * Jackson {@link BeanPropertyWriter} decorator that gates a single
 * restricted property at serialisation time.
 *
 * <p>
 * Wraps a property writer for a
 * {@code @RestrictedField}-annotated DTO component. It does not decide
 * the read restriction itself: on every serialisation call it asks
 * {@link FieldDisclosureDecisions} — the one rule every output format
 * honours, so JSON cannot drift from a spreadsheet or a delimited-text
 * export — and then either:
 * </p>
 * <ul>
 * <li>delegates to the underlying writer when the principal is
 * authorised, OR</li>
 * <li>masks the value via {@link #maskApplier} when the principal
 * lacks the role.</li>
 * </ul>
 *
 * <p>
 * For {@link MaskStrategy#EXCLUDE} (the default) the property is
 * simply omitted from the output. For the rendering strategies
 * ({@link MaskStrategy#FULL}, {@link MaskStrategy#LAST_FOUR}, etc.)
 * the value is stringified and written under the original property
 * name. The mask is applied to a string view of the value — non-
 * string types are stringified via {@code Object::toString} before
 * masking.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedFieldPropertyWriter extends BeanPropertyWriter {

    private static final long serialVersionUID = 1L;

    /** The per-field authorisation configuration. */
    private final RuntimeRestrictedFieldConfig config;

    /** The shared read-restriction rule every output format honours. */
    private final FieldDisclosureDecisions disclosures;

    /** The masking function — typically {@code MaskApplier::apply}. */
    private final BiFunction<String, MaskFunction, String> maskApplier;

    /**
     * Wraps the delegate writer with field-level authorisation.
     *
     * @param base        the delegate writer for the property.
     * @param config      the resolved per-field configuration.
     * @param disclosures the shared read-restriction rule.
     * @param maskApplier the masking function (typically
     *                    {@code MaskApplier::apply}).
     */
    RestrictedFieldPropertyWriter(
        final BeanPropertyWriter base, final RuntimeRestrictedFieldConfig config,
        final FieldDisclosureDecisions disclosures, final BiFunction<String, MaskFunction, String> maskApplier) {

        super(base);
        this.config = config;
        this.disclosures = disclosures;
        this.maskApplier = maskApplier;
    }

    @Override
    @SuppressWarnings("checkstyle:IllegalThrows")
    public void serializeAsProperty(final Object bean, final JsonGenerator gen, final SerializationContext ctxt)
        throws Exception {

        final FieldDisclosure disclosure = disclosureFor(ctxt);

        if (disclosure == FieldDisclosure.VISIBLE) {

            super.serializeAsProperty(bean, gen, ctxt);
        } else if (disclosure == FieldDisclosure.MASKED) {

            writeMasked(bean, gen);
        }
    }

    private FieldDisclosure disclosureFor(final SerializationContext ctxt) {

        if (Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE))) {

            return FieldDisclosure.VISIBLE;
        }
        return disclosures.decide(config);
    }

    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    private void writeMasked(final Object bean, final JsonGenerator gen) throws Exception {

        final Object raw = get(bean);

        if (raw == null) {

            return;
        }
        final String masked = maskApplier.apply(raw.toString(), config.mask());

        if (masked != null) {

            gen.writeName(getName());
            gen.writeString(masked);
        }
    }
}
