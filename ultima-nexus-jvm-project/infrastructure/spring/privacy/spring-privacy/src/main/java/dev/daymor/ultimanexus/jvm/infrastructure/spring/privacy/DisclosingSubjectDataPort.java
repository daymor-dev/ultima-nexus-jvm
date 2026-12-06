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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.util.LinkedHashMap;
import java.util.Map;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosure;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;

/**
 * Applies the caller's field restrictions to a subject export.
 *
 * <p>
 * A field the caller may not read on the entity itself must not become
 * readable through the privacy endpoint. Without this, an access export
 * would be a way to read around every {@code @RestrictedField} in the
 * application — and the endpoint is, by design, one an operator can call
 * about any subject.
 * </p>
 *
 * <p>
 * The decision is the same one the serializers and the tabular export make,
 * taken through the shared {@link FieldDisclosureDecisions}, so the rule
 * lives in one place and cannot drift between surfaces. Erasure is passed
 * through untouched: what a caller may not <em>see</em> has no bearing on
 * what must be <em>removed</em>.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @since  0.9.0
 */
public class DisclosingSubjectDataPort implements SubjectDataPort {

    /** The port whose reads are disclosed. */
    private final SubjectDataPort delegate;

    /** The shared field-disclosure decisions. */
    private final FieldDisclosureDecisions decisions;

    /** Resolves an entity type name to the DTO the restrictions are declared against. */
    private final SubjectDisclosureTypes disclosureTypes;

    /**
     * Creates a disclosing port over the raw one.
     *
     * @param delegate        the port whose reads are disclosed.
     * @param decisions       the shared field-disclosure decisions.
     * @param disclosureTypes the entity-type to restricted-type mapping.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The delegate port and disclosure decisions are shared singleton collaborators supplied by "
            + "the container; wrapping one is the whole purpose of this decorator.")
    public DisclosingSubjectDataPort(
        final SubjectDataPort delegate, final FieldDisclosureDecisions decisions,
        final SubjectDisclosureTypes disclosureTypes) {

        this.delegate = delegate;
        this.decisions = decisions;
        this.disclosureTypes = disclosureTypes;
    }

    @Override
    public SubjectExport export(final SubjectRef subject) {

        final SubjectExport raw = delegate.export(subject);
        return SubjectExport.of(raw.subject(), raw.generatedAt(), raw.records().stream().map(this::disclose).toList());
    }

    @Override
    public ErasureReport erase(final SubjectRef subject, final ErasureStrategy strategy) {

        return delegate.erase(subject, strategy);
    }

    private SubjectRecord disclose(final SubjectRecord record) {

        final Class<?> restrictedType = disclosureTypes.typeOf(record.entityType());

        if (restrictedType == null) {

            return record;
        }
        final Map<String, @Nullable Object> disclosed = new LinkedHashMap<>();

        for (final Map.Entry<String, @Nullable Object> entry: record.values().entrySet()) {

            applyDisclosure(restrictedType, entry, disclosed);
        }
        return SubjectRecord.of(record.entityType(), record.entityId(), disclosed);
    }

    private void applyDisclosure(
        final Class<?> restrictedType, final Map.Entry<String, @Nullable Object> entry,
        final Map<String, @Nullable Object> disclosed) {

        final String field = entry.getKey();
        final FieldDisclosure disclosure = decisions.decide(restrictedType, field);

        if (disclosure == FieldDisclosure.HIDDEN) {

            return;
        }

        if (disclosure == FieldDisclosure.MASKED) {

            disclosed.put(field, mask(restrictedType, field, entry.getValue()));
            return;
        }
        disclosed.put(field, entry.getValue());
    }

    private @Nullable String mask(final Class<?> restrictedType, final String field, final @Nullable Object value) {

        final MaskStrategy strategy = decisions.maskOf(restrictedType, field);

        if (strategy == null || value == null) {

            return null;
        }
        return MaskApplier.apply(String.valueOf(value), strategy);
    }

    /**
     * Maps an entity type name to the type its field restrictions are
     * declared against.
     *
     * <p>
     * A separate seam because the privacy contribution reports an entity by
     * name, while field restrictions are registered against the generated
     * DTO class the serializers see.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface SubjectDisclosureTypes {

        /**
         * Returns the type whose restrictions govern this entity's fields.
         *
         * @param  entityType the entity's simple name.
         * @return            the restricted type, or {@code null} when the
         *                    entity declares no field restrictions.
         */
        @Nullable
        Class<?> typeOf(String entityType);
    }
}
