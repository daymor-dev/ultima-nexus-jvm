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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * The one resolution of which of an entity's fields only some principals may
 * write, shared by every write surface that checks them itself.
 *
 * <p>
 * A REST body passes the serializer's write guard. The command line, broker
 * messages and the generated forms do not, so their generators emit the
 * check from this list instead — and because they all read the same list, a
 * field refused on one surface is refused on each. A field is listed when its
 * {@code @RestrictedField} applies on write and the entity enables its
 * {@code @Secured} runtime, the same condition under which the REST guard is
 * registered.
 * </p>
 *
 * <p>
 * A listed field is required on create when the stored row cannot hold it
 * absent: it declares a presence constraint, or it is a non-null,
 * non-primitive value that no relationship or collection stands for. Such a
 * field decides who can create the entity at all — only a principal holding
 * one of its roles — which is why a surface reports a create without it as a
 * missing field and a form tells a principal lacking the role that it cannot
 * create rather than offering it.
 * </p>
 *
 * {@snippet :
 *
 * for (RestrictedWriteRules.Rule rule: RestrictedWriteRules.of(metadata)) {
 *
 *     String field = rule.field();              // "salary"
 *     List<String> roles = rule.roles();        // ["PAYROLL"]
 *     boolean required = rule.requiredOnCreate(); // true
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RestrictedWriteRules {

    /** The name of the property component both rule records require. */
    private static final String PROPERTY = "property";

    private RestrictedWriteRules() {

        // Not instantiable
    }

    /**
     * Returns the entity's write-restricted fields, in declaration order.
     *
     * @param  metadata the entity metadata.
     * @return          the rules; empty when the entity restricts no write or
     *                  does not enable its security runtime.
     */
    public static List<Rule> of(final EntityMetadata metadata) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        final Map<String, RestrictedFieldConfig> restricted = security.restrictedFields();

        if (!security.enabled() || restricted.isEmpty()) {

            return List.of();
        }
        final List<Rule> rules = new ArrayList<>(restricted.size());

        for (final PropertyDescriptor property: metadata.properties()) {

            final RestrictedFieldConfig config = restricted.get(property.fieldName());

            if (config != null && config.onWrite() && !config.roles().isEmpty()) {

                rules.add(new Rule(property, config.roles(), requiredOnCreate(property)));
            }
        }
        return List.copyOf(rules);
    }

    /**
     * Returns the entity's fields a principal without their roles reads
     * masked, in declaration order — those whose mask may not be written back.
     *
     * {@snippet :
     *
     * for (RestrictedWriteRules.MaskedRule rule: RestrictedWriteRules.maskedReads(metadata)) {
     *
     *     MaskStrategy mask = rule.mask(); // LAST_FOUR
     * }
     * }
     *
     * @param  metadata the entity metadata.
     * @return          the rules; empty when no field is masked on read or the
     *                  entity does not enable its security runtime.
     */
    public static List<MaskedRule> maskedReads(final EntityMetadata metadata) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        final Map<String, RestrictedFieldConfig> restricted = security.restrictedFields();

        if (!security.enabled() || restricted.isEmpty()) {

            return List.of();
        }
        final List<MaskedRule> rules = new ArrayList<>(restricted.size());

        for (final PropertyDescriptor property: metadata.properties()) {

            final RestrictedFieldConfig config = restricted.get(property.fieldName());

            if (config != null
                && !config.onWrite()
                && config.onRead()
                && config.mask() != MaskStrategy.EXCLUDE
                && !config.roles().isEmpty()) {

                rules.add(new MaskedRule(property, config.roles(), config.mask()));
            }
        }
        return List.copyOf(rules);
    }

    /**
     * Returns every role that admits a write to one of the entity's restricted
     * fields — the roles a principal needs to write the whole row.
     *
     * {@snippet :
     *
     * Set<String> roles = RestrictedWriteRules.allRoles(RestrictedWriteRules.of(metadata)); // [PAYROLL]
     * }
     *
     * @param  rules the entity's rules.
     * @return       the roles, in first-seen order.
     */
    public static Set<String> allRoles(final List<Rule> rules) {

        final Set<String> roles = new LinkedHashSet<>();

        for (final Rule rule: rules) {

            roles.addAll(rule.roles());
        }
        return Collections.unmodifiableSet(roles);
    }

    private static boolean requiredOnCreate(final PropertyDescriptor property) {

        return declaresPresence(property) || storedNonNull(property);
    }

    private static boolean declaresPresence(final PropertyDescriptor property) {

        return AnnotationSpecs.containsAnnotation(property.annotations(), ProcessorClassNames.NOT_NULL)
            || AnnotationSpecs.containsAnnotation(property.annotations(), ProcessorClassNames.NOT_BLANK)
            || AnnotationSpecs.containsAnnotation(property.annotations(), ProcessorClassNames.NOT_EMPTY);
    }

    private static boolean storedNonNull(final PropertyDescriptor property) {

        return !property.isNullable()
            && !property.type().isPrimitive()
            && !property.isRelationship()
            && !property.isEmbeddable()
            && !property.isAutoEmbeddable()
            && !(property.type() instanceof ParameterizedTypeName)
            && !(property.type() instanceof ArrayTypeName);
    }

    /**
     * One write-restricted field.
     *
     * @param  property         the restricted property.
     * @param  roles            the roles admitted to write it, never empty.
     * @param  requiredOnCreate whether a create must carry it.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Rule(PropertyDescriptor property, List<String> roles, boolean requiredOnCreate) {

        /**
         * Canonical constructor rejecting an absent property and copying the
         * roles.
         *
         * @param property         the restricted property.
         * @param roles            the roles admitted to write it.
         * @param requiredOnCreate whether a create must carry it.
         */
        public Rule {

            Objects.requireNonNull(property, PROPERTY);
            roles = List.copyOf(roles);
        }

        /**
         * Returns the restricted field's name.
         *
         * @return the field name.
         */
        public String field() {

            return property.fieldName();
        }
    }

    /**
     * A field read masked by a principal without its roles, whose mask a write
     * must not carry.
     *
     * @param  property the field's property.
     * @param  roles    the roles reading it in full.
     * @param  mask     the strategy masking it for everyone else.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record MaskedRule(PropertyDescriptor property, List<String> roles, MaskStrategy mask) {

        /**
         * Canonical constructor rejecting absent components.
         *
         * @param property the field's property.
         * @param roles    the roles reading it in full.
         * @param mask     the masking strategy.
         */
        public MaskedRule {

            Objects.requireNonNull(property, PROPERTY);
            Objects.requireNonNull(mask, "mask");
            roles = List.copyOf(roles);
        }

        /**
         * Returns the field's name.
         *
         * @return the field name.
         */
        public String field() {

            return property.fieldName();
        }
    }
}
