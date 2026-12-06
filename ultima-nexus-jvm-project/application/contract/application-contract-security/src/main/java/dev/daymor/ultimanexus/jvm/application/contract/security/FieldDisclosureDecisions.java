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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * Decides what a caller may see of a restricted field, for any writer.
 *
 * <p>
 * The read-restriction rule is small but easy to get subtly wrong, and
 * getting it wrong leaks data. Rather than restate it in each output
 * format, every writer asks this one service and honours the
 * {@link FieldDisclosure} it returns. JSON serialization, a spreadsheet
 * writer, and a delimited-text writer therefore cannot drift apart, and
 * a newly added format inherits the rule instead of reimplementing it.
 * </p>
 *
 * <p>
 * The rule itself: a field with no read restriction is
 * {@link FieldDisclosure#VISIBLE}. A restricted field is
 * {@link FieldDisclosure#VISIBLE} to a caller holding any one of its
 * roles. To everyone else it is {@link FieldDisclosure#HIDDEN} when its
 * strategy is {@link MaskStrategy#EXCLUDE}, and
 * {@link FieldDisclosure#MASKED} otherwise. An unauthenticated caller
 * holds no roles and so never lifts a restriction.
 * </p>
 *
 * {@snippet :
 * FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(registry, accessor);
 *
 * if (decisions.decide(InvoiceDto.class, "total") == FieldDisclosure.VISIBLE) {
 *
 *     writeColumn("total");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FieldDisclosure
 * @see    RestrictedFieldRegistry
 * @since  0.9.0
 */
public class FieldDisclosureDecisions {

    /** The per-DTO restricted-field configuration. */
    private final RestrictedFieldRegistry registry;

    /** The accessor answering who the caller is and what roles they hold. */
    private final SecurityContextAccessor accessor;

    /**
     * Creates a decision service over a registry and a caller context.
     *
     * @param restrictedFieldRegistry the per-DTO restricted-field
     *                                configuration.
     * @param securityContextAccessor the accessor answering who the
     *                                caller is and what roles they hold.
     */
    public FieldDisclosureDecisions(
        final RestrictedFieldRegistry restrictedFieldRegistry, final SecurityContextAccessor securityContextAccessor) {

        this.registry = Objects.requireNonNull(restrictedFieldRegistry, "restrictedFieldRegistry");
        this.accessor = Objects.requireNonNull(securityContextAccessor, "securityContextAccessor");
    }

    /**
     * Decides what the current caller may see of one field.
     *
     * @param  dtoType   the type carrying the field, as registered.
     * @param  fieldName the field's name.
     * @return           the disclosure the caller is entitled to, never
     *                   {@code null}.
     */
    public FieldDisclosure decide(final Class<?> dtoType, final String fieldName) {

        return decide(registry.forField(dtoType, fieldName));
    }

    /**
     * Decides what the current caller may see, given a field's already
     * resolved configuration.
     *
     * <p>
     * This is the same rule as {@link #decide(Class, String)} for a
     * caller that already holds the configuration and would gain nothing
     * from a second registry lookup — a serializer that resolved it once
     * when the property was bound, for instance. Both entry points share
     * one implementation so the rule cannot drift between them.
     * </p>
     *
     * @param  config the field's resolved configuration, or {@code null}
     *                when the field carries no read restriction.
     * @return        the disclosure the caller is entitled to, never
     *                {@code null}.
     */
    public FieldDisclosure decide(final @Nullable RuntimeRestrictedFieldConfig config) {

        if (config == null || !config.onRead() || isAuthorised(config)) {

            return FieldDisclosure.VISIBLE;
        }

        if (config.mask() == MaskStrategy.EXCLUDE) {

            return FieldDisclosure.HIDDEN;
        }
        return FieldDisclosure.MASKED;
    }

    /**
     * Returns the masking strategy to apply to a field the caller may
     * see only in masked form.
     *
     * @param  dtoType   the type carrying the field, as registered.
     * @param  fieldName the field's name.
     * @return           the field's masking strategy, or {@code null}
     *                   when the field carries no read restriction.
     */
    @Nullable
    public MaskStrategy maskOf(final Class<?> dtoType, final String fieldName) {

        final RuntimeRestrictedFieldConfig config = registry.forField(dtoType, fieldName);

        if (config == null) {

            return null;
        }
        return config.mask();
    }

    private boolean isAuthorised(final RuntimeRestrictedFieldConfig config) {

        // hasRole is contractually false when no principal is bound, so an
        // anonymous caller lifts no restriction without a separate check.
        for (final String role: config.roles()) {

            if (accessor.hasRole(role)) {

                return true;
            }
        }
        return false;
    }
}
