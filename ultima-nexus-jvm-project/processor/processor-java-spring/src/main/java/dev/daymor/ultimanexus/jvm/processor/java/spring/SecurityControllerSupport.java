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

import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.function.Function;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Codegen helper that weaves Spring Security
 * {@code @PreAuthorize} onto generated controller handlers when —
 * and only when — the resolved {@link SecurityConfig} carries a
 * non-empty per-operation {@code @PreAuth} SpEL slot.
 *
 * <p>
 * The framework's primary authorisation mechanism is HTTP-layer
 * URL authorisation contributed by an
 * {@code EntitySecurityContribution} bean (one per
 * {@code @Secured} entity); the role matrix flows through the
 * security filter chain before Spring MVC parses the request body,
 * so unauthorised requests receive {@code 403} regardless of body
 * validity. This is the right tier for a role-matrix decision.
 * </p>
 *
 * <p>
 * Custom per-operation SpEL ({@code @PreAuth(save = "#this.owns(...)")})
 * is the exception — it cannot be expressed as a URL rule because
 * it depends on the runtime arguments to the handler. For those
 * cases {@link #resolvePreAuthorize(SecurityConfig, Operation)}
 * emits a method-level {@code @PreAuthorize} carrying the custom
 * SpEL; {@link #applyPreAuthorize(MethodSpec.Builder,
 * SecurityConfig, Operation)} and
 * {@link #withPreAuthorize(MethodSpec, SecurityConfig, Operation)}
 * are convenience facades over the same resolution.
 * </p>
 *
 * <p>
 * When {@link SecurityConfig#enabled()} is {@code false} OR the
 * operation has no {@code @PreAuth} slot, every entry point
 * returns empty / leaves the method unchanged — generated code
 * carries no Spring Security dependency.
 * </p>
 *
 * {@snippet :
 *
 * SecurityConfig config = metadata.dtoContext().securityConfig();
 *
 * // From HateoasControllerSupport for per-operation custom SpEL only:
 * MethodSpec.Builder save = MethodSpec.methodBuilder("save");
 * SecurityControllerSupport.applyPreAuthorize(save, config, Operation.SAVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityConfig
 * @since  0.9.0
 */
public final class SecurityControllerSupport {

    /** SpEL variable naming the request body in a {@code @PreAuth} expression (the handler's parameter name). */
    public static final String BODY_VARIABLE = "#body";

    /** Deprecated alias of {@link #BODY_VARIABLE}, the name earlier documentation used. */
    public static final String LEGACY_REQUEST_VARIABLE = "#request";

    /** {@code @PreAuthorize} member name. */
    private static final String VALUE_MEMBER = "value";

    /** Quote delimiting a SpEL string literal. */
    private static final char SINGLE_QUOTE = '\'';

    private SecurityControllerSupport() {

        // Not instantiable
    }

    /**
     * Rewrites the deprecated {@code #request} variable of a {@code @PreAuth} expression to the canonical
     * {@code #body}. Every generated single-resource handler (save, updateById, patchById, deleteById and their async
     * and HATEOAS variants) names its request-body parameter {@code body} and its path identifier {@code id}, and
     * method security binds {@code #body} and {@code #id} from those parameter names; {@code #request} was documented
     * for a while but never bound, so the generator maps it onto {@code #body}. Text inside single-quoted SpEL string
     * literals and longer identifiers such as {@code #requestId} are left untouched.
     *
     * @param  expression the SpEL as written on {@code @PreAuth}.
     * @return            the expression with {@code #request} replaced by {@code #body}.
     */
    public static String canonicalise(final String expression) {

        final StringBuilder out = new StringBuilder(expression.length());
        boolean inLiteral = false;
        int index = 0;

        while (index < expression.length()) {

            final char current = expression.charAt(index);

            if (current == SINGLE_QUOTE) {

                inLiteral = !inLiteral;
            }

            if (!inLiteral
                && expression.startsWith(LEGACY_REQUEST_VARIABLE, index)
                && !isIdentifierPart(expression, index + LEGACY_REQUEST_VARIABLE.length())) {

                out.append(BODY_VARIABLE);
                index += LEGACY_REQUEST_VARIABLE.length();
            } else {

                out.append(current);
                index++;
            }
        }
        return out.toString();
    }

    private static boolean isIdentifierPart(final String text, final int index) {

        return index < text.length() && Character.isJavaIdentifierPart(text.charAt(index));
    }

    /**
     * Builds a {@code @PreAuthorize} annotation that restricts a
     * handler to the given roles, for a business-action endpoint whose
     * {@code @Action(roles = ...)} declares an explicit allow-list.
     *
     * <p>
     * Unlike the entity role matrix — enforced one tier earlier as a
     * filter-chain URL rule via {@code EntitySecurityContribution}, whose
     * {@code /**} matcher already covers every action sub-path — an
     * explicit per-action role list is a method-level decision and maps
     * to {@code @PreAuthorize("hasAnyRole('A', 'B')")}. An action that
     * declares no roles inherits the entity matrix through that existing
     * URL rule and needs no annotation, so this is only called for a
     * non-empty list.
     * </p>
     *
     * @param  roles the non-empty explicit role allow-list.
     * @return       the {@code @PreAuthorize} annotation spec.
     */
    public static AnnotationSpec preAuthorizeForRoles(final List<String> roles) {

        return AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE)
            .addMember(VALUE_MEMBER, "$S", rolesExpression(roles))
            .build();
    }

    /**
     * Builds the expression admitting a caller holding any of the roles.
     *
     * @param  roles the non-empty role allow-list.
     * @return       the {@code hasAnyRole(...)} expression.
     */
    public static String rolesExpression(final List<String> roles) {

        final StringJoiner joiner = new StringJoiner(", ", "hasAnyRole(", ")");

        for (final String role: roles) {

            joiner.add("'" + role + "'");
        }
        return joiner.toString();
    }

    /**
     * Returns the {@code @PreAuthorize} {@link AnnotationSpec} for
     * a specific operation, or {@link Optional#empty()} when the
     * security config is disabled.
     *
     * @param  config the resolved per-entity security config.
     * @param  op     the controller operation being emitted.
     * @return        the annotation to attach to the generated
     *                handler, or empty when security is disabled.
     */
    public static Optional<AnnotationSpec> resolvePreAuthorize(final SecurityConfig config, final Operation op) {

        if (!config.enabled()) {

            return Optional.empty();
        }
        final String override = op.preAuthSlot(config.preAuth());

        if (override.isEmpty()) {

            return Optional.empty();
        }
        return Optional.of(AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE)
            .addMember(VALUE_MEMBER, "$S", canonicalise(override))
            .build());
    }

    /**
     * Applies the {@code @PreAuthorize} annotation to a method
     * builder when security is enabled. Convenience for sites that
     * already build a method override (notably the HATEOAS weave).
     *
     * @param method the method builder to annotate.
     * @param config the resolved per-entity security config.
     * @param op     the controller operation being emitted.
     */
    public static
        void applyPreAuthorize(final MethodSpec.Builder method, final SecurityConfig config, final Operation op) {

        resolvePreAuthorize(config, op).ifPresent(method::addAnnotation);
    }

    /**
     * Returns the method with a {@code @PreAuthorize} annotation
     * applied when security is enabled, or the original method
     * unchanged when security is disabled. Convenience for sites
     * that build immutable {@link MethodSpec} instances and need a
     * security-aware wrapper without manual {@code toBuilder} +
     * {@code build} ceremony.
     *
     * @param  base   the immutable method spec to weave security
     *                onto.
     * @param  config the resolved per-entity security config.
     * @param  op     the controller operation being emitted.
     * @return        the method with the security annotation, or
     *                the original method when security is disabled.
     */
    public static MethodSpec withPreAuthorize(final MethodSpec base, final SecurityConfig config, final Operation op) {

        if (!config.enabled()) {

            return base;
        }
        final MethodSpec.Builder reopened = base.toBuilder();
        applyPreAuthorize(reopened, config, op);
        return reopened.build();
    }

    /**
     * Controller-level operation categorisation used by the
     * security weave to pick the SpEL expression for a handler.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Operation {

        /** {@code findById} read handler. */
        FIND_BY_ID(OperationKind.READ, SlotKey.FIND_BY_ID),

        /** {@code findAll} or {@code findAllFiltered} read handler. */
        FIND_ALL(OperationKind.READ, SlotKey.FIND_ALL),

        /** {@code existsById} read handler. */
        EXISTS_BY_ID(OperationKind.READ, SlotKey.FIND_BY_ID),

        /** {@code aggregateFiltered} read handler. */
        AGGREGATE_FILTERED(OperationKind.READ, SlotKey.FIND_ALL),

        /** {@code countFiltered} read handler. */
        COUNT_FILTERED(OperationKind.READ, SlotKey.FIND_ALL),

        /** {@code findByIdOnTheFlyProjected} read handler. */
        FIND_BY_ID_ON_THE_FLY(OperationKind.READ, SlotKey.FIND_BY_ID),

        /** {@code findAllOnTheFlyProjected} / {@code findAllFilteredOnTheFlyProjected} read handler. */
        FIND_ALL_ON_THE_FLY(OperationKind.READ, SlotKey.FIND_ALL),

        /** {@code findByIdProjected} (named-projection) read handler. */
        FIND_BY_ID_PROJECTED(OperationKind.READ, SlotKey.FIND_BY_ID),

        /** {@code findAllProjected} / {@code findAllFilteredProjected} (named-projection) read handler. */
        FIND_ALL_PROJECTED(OperationKind.READ, SlotKey.FIND_ALL),

        /** {@code save} write handler. */
        SAVE(OperationKind.WRITE, SlotKey.SAVE),

        /** {@code updateById} write handler. */
        UPDATE_BY_ID(OperationKind.WRITE, SlotKey.UPDATE_BY_ID),

        /** {@code patchById} write handler. */
        PATCH_BY_ID(OperationKind.WRITE, SlotKey.PATCH_BY_ID),

        /** {@code saveAll} bulk write handler. */
        BULK_SAVE_ALL(OperationKind.WRITE, SlotKey.SAVE),

        /** {@code updateAll} bulk write handler. */
        BULK_UPDATE_ALL(OperationKind.WRITE, SlotKey.UPDATE_BY_ID),

        /** {@code patchAll} bulk write handler. */
        BULK_PATCH_ALL(OperationKind.WRITE, SlotKey.PATCH_BY_ID),

        /** {@code updateAllFiltered} predicate-driven bulk write handler. */
        BULK_UPDATE_FILTERED(OperationKind.WRITE, SlotKey.UPDATE_BY_ID),

        /** {@code patchAllFiltered} predicate-driven bulk write handler. */
        BULK_PATCH_FILTERED(OperationKind.WRITE, SlotKey.PATCH_BY_ID),

        /** {@code deleteById} delete handler. */
        DELETE_BY_ID(OperationKind.DELETE, SlotKey.DELETE_BY_ID),

        /** {@code deleteAllById} bulk delete handler. */
        BULK_DELETE_ALL_BY_ID(OperationKind.DELETE, SlotKey.DELETE_BY_ID),

        /** {@code deleteAllFiltered} predicate-driven bulk delete handler. */
        BULK_DELETE_FILTERED(OperationKind.DELETE, SlotKey.DELETE_BY_ID);

        /** The category used to pick the role list. */
        private final OperationKind kind;

        /** The slot key indexing into {@link SecurityPreAuthConfig}. */
        private final SlotKey slotKey;

        Operation(final OperationKind kind, final SlotKey slotKey) {

            this.kind = kind;
            this.slotKey = slotKey;
        }

        /**
         * Returns the per-operation SpEL slot value from the
         * resolved configuration.
         *
         * <p>
         * Only the six core CRUD operations carry dedicated
         * {@code @PreAuth} slots — bulk and projection operations
         * inherit the role-matrix decision and return an empty
         * string (no per-op SpEL override).
         * </p>
         *
         * @param  preAuth the resolved per-operation overrides.
         * @return         the SpEL string for this operation; empty
         *                 when no override is configured.
         */
        public String preAuthSlot(final SecurityPreAuthConfig preAuth) {

            return slotKey.read(preAuth);
        }

        /**
         * Returns the per-category role list this operation
         * consults from the matrix.
         *
         * @param  matrix the role matrix.
         * @return        the effective role list.
         */
        public List<String> rolesFrom(final SecurityRoleMatrix matrix) {

            return switch (kind) {

                case READ -> matrix.readRoles();
                case WRITE -> matrix.writeRoles();
                case DELETE -> matrix.effectiveDeleteRoles();
            };
        }
    }

    /**
     * Internal categorisation of an operation, used only to pick
     * the role list from the matrix.
     */
    private enum OperationKind {

        /** Read operation. */
        READ,

        /** Write operation (save / update / patch). */
        WRITE,

        /** Delete operation. */
        DELETE
    }

    /**
     * Internal index into the six SpEL slots on
     * {@link SecurityPreAuthConfig}. Bulk and projection operations
     * share their slot with the underlying CRUD operation
     * ({@code saveAll} reuses {@code save}, {@code aggregateFiltered}
     * reuses {@code findAll}, etc.).
     */
    private enum SlotKey {

        /** {@link SecurityPreAuthConfig#findById()}. */
        FIND_BY_ID(SecurityPreAuthConfig::findById),

        /** {@link SecurityPreAuthConfig#findAll()}. */
        FIND_ALL(SecurityPreAuthConfig::findAll),

        /** {@link SecurityPreAuthConfig#save()}. */
        SAVE(SecurityPreAuthConfig::save),

        /** {@link SecurityPreAuthConfig#updateById()}. */
        UPDATE_BY_ID(SecurityPreAuthConfig::updateById),

        /** {@link SecurityPreAuthConfig#patchById()}. */
        PATCH_BY_ID(SecurityPreAuthConfig::patchById),

        /** {@link SecurityPreAuthConfig#deleteById()}. */
        DELETE_BY_ID(SecurityPreAuthConfig::deleteById);

        /** The slot accessor. */
        private final Function<SecurityPreAuthConfig, String> accessor;

        SlotKey(final Function<SecurityPreAuthConfig, String> accessor) {

            this.accessor = accessor;
        }

        String read(final SecurityPreAuthConfig preAuth) {

            return accessor.apply(preAuth);
        }
    }
}
