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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the security annotations off a language-neutral declaration into a
 * {@link SecurityConfig}.
 *
 * <p>
 * Returns {@link SecurityConfig#disabled()} when the declaration carries no
 * {@code @Secured}; otherwise reads the declared attributes, walks the
 * properties for {@code @RestrictedField}, and surfaces compile-time
 * diagnostics for invalid combinations.
 * </p>
 *
 * {@snippet :
 *
 * SecurityConfig config = SourceSecurityConfigReader.read(sourceType, environment);
 *
 * if (config.fieldAccess()) {
 *
 *     // emit the per-field authorization filter
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityConfig
 * @since  0.9.0
 */
public final class SourceSecurityConfigReader {

    /** The {@code @Secured} annotation FQN. */
    private static final String SECURED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** The {@code @RestrictedField} annotation FQN. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The {@code @DtoField} annotation FQN. */
    private static final String DTO_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoField";

    /** The {@code @DtoField.only} attribute name. */
    private static final String ONLY_ATTR = "only";

    /** The {@code DtoTarget.NONE} enum constant name. */
    private static final String DTO_TARGET_NONE = "NONE";

    /** The {@code @Secured.readRoles} attribute name. */
    private static final String READ_ROLES_ATTR = "readRoles";

    /** The {@code @Secured.writeRoles} attribute name. */
    private static final String WRITE_ROLES_ATTR = "writeRoles";

    /** The {@code @Secured.deleteRoles} attribute name. */
    private static final String DELETE_ROLES_ATTR = "deleteRoles";

    /** The {@code @Secured.preAuthorize} attribute name. */
    private static final String PRE_AUTHORIZE_ATTR = "preAuthorize";

    /** The {@code @Secured.fieldAccess} attribute name. */
    private static final String FIELD_ACCESS_ATTR = "fieldAccess";

    /** The {@code @Secured.csrf} attribute name. */
    private static final String CSRF_ATTR = "csrf";

    /** The {@code @Secured.cors} attribute name. */
    private static final String CORS_ATTR = "cors";

    /** The {@code @PreAuth.findById} attribute name. */
    private static final String FIND_BY_ID_ATTR = "findById";

    /** The {@code @PreAuth.findAll} attribute name. */
    private static final String FIND_ALL_ATTR = "findAll";

    /** The {@code @PreAuth.save} attribute name. */
    private static final String SAVE_ATTR = "save";

    /** The {@code @PreAuth.updateById} attribute name. */
    private static final String UPDATE_BY_ID_ATTR = "updateById";

    /** The {@code @PreAuth.patchById} attribute name. */
    private static final String PATCH_BY_ID_ATTR = "patchById";

    /** The {@code @PreAuth.deleteById} attribute name. */
    private static final String DELETE_BY_ID_ATTR = "deleteById";

    /** The {@code @Cors.origins} attribute name. */
    private static final String ORIGINS_ATTR = "origins";

    /** The {@code @Cors.methods} attribute name. */
    private static final String METHODS_ATTR = "methods";

    /** The {@code @Cors.headers} attribute name. */
    private static final String HEADERS_ATTR = "headers";

    /** The {@code @Cors.allowCredentials} attribute name. */
    private static final String ALLOW_CREDENTIALS_ATTR = "allowCredentials";

    /** The {@code @RestrictedField.roles} attribute name. */
    private static final String ROLES_ATTR = "roles";

    /** The {@code @RestrictedField.onRead} attribute name. */
    private static final String ON_READ_ATTR = "onRead";

    /** The {@code @RestrictedField.onWrite} attribute name. */
    private static final String ON_WRITE_ATTR = "onWrite";

    /** The {@code @RestrictedField.mask} attribute name. */
    private static final String MASK_ATTR = "mask";

    /** Shared diagnostic prefix for the {@code @RestrictedField} compile-time warnings. */
    private static final String RESTRICTED_FIELD_PREFIX = "@RestrictedField is present on components ";

    private SourceSecurityConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the security configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * SecurityConfig config = SourceSecurityConfigReader.read(sourceType, environment);
     * }
     *
     * @param  sourceType  the annotated declaration.
     * @param  environment the diagnostic sink used for cross-attribute
     *                     validation.
     * @return             the resolved {@link SecurityConfig} — never
     *                     {@code null}.
     */
    public static SecurityConfig read(final SourceType sourceType, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> secured = sourceType.annotation(SECURED_FQN);
        final Map<String, RestrictedFieldConfig> restrictedFields = readFieldRestrictions(sourceType, environment);

        if (secured.isEmpty()) {

            warnIfRestrictedFieldsWithoutSecured(sourceType, restrictedFields, environment);
            return SecurityConfig.disabled();
        }
        final SourceAnnotation annotation = secured.get();
        final SecurityRoleMatrix roleMatrix = new SecurityRoleMatrix(annotation.stringArrayValue(READ_ROLES_ATTR),
            annotation.stringArrayValue(WRITE_ROLES_ATTR), annotation.stringArrayValue(DELETE_ROLES_ATTR));
        final boolean fieldAccess = annotation.booleanValue(FIELD_ACCESS_ATTR).orElse(false);
        final CsrfMode csrfMode = csrfMode(annotation.enumValue(CSRF_ATTR));
        final SecurityCorsConfig cors = readCors(annotation.annotationValue(CORS_ATTR));
        validateCors(sourceType, environment, cors);
        warnIfRestrictedFieldsWithoutFieldAccess(sourceType, restrictedFields, fieldAccess, environment);
        return new SecurityConfig(true, roleMatrix, readPreAuth(annotation.annotationValue(PRE_AUTHORIZE_ATTR)),
            fieldAccess, csrfMode, cors, restrictedFields);
    }

    /**
     * Returns the roles a declaration admits to write its rows, without resolving
     * the rest of its security configuration.
     *
     * <p>
     * For a type read from the other side of a relationship: a link to one of its
     * rows changes that row's use, so it takes the same roles its own writes do.
     * The declaration is not being generated here, so none of its diagnostics are
     * reported.
     * </p>
     *
     * {@snippet :
     *
     * List<String> linkRoles = SourceSecurityConfigReader.writeRoles(tagType); // ["LISTENER"]
     * }
     *
     * @param  sourceType the related declaration.
     * @return            its declared write roles, empty when it is not secured.
     */
    public static List<String> writeRoles(final SourceType sourceType) {

        return sourceType.annotation(SECURED_FQN)
            .map(secured -> secured.stringArrayValue(WRITE_ROLES_ATTR))
            .orElse(List.of());
    }

    /**
     * Walks the declaration's properties and returns the per-property
     * {@link RestrictedFieldConfig} resolved from any
     * {@code @RestrictedField} annotations. Declaration order is preserved.
     *
     * {@snippet :
     *
     * Map<String, RestrictedFieldConfig> restricted
     *     = SourceSecurityConfigReader.readFieldRestrictions(sourceType, environment);
     * }
     *
     * @param  sourceType  the annotated declaration.
     * @param  environment the diagnostic sink used for the
     *                     {@code @RestrictedField + @DtoField(only = NONE)}
     *                     compile-time error.
     * @return             the per-property restricted-field configuration;
     *                     empty when no property carries the annotation.
     */
    public static Map<String, RestrictedFieldConfig> readFieldRestrictions(
        final SourceType sourceType, final SourceEnvironment environment) {

        final Map<String, RestrictedFieldConfig> result = new LinkedHashMap<>();

        for (final SourceProperty property: sourceType.properties()) {

            final Optional<SourceAnnotation> restricted = property.annotation(RESTRICTED_FIELD_FQN);

            if (restricted.isEmpty()) {

                continue;
            }
            errorIfDtoFieldOnlyNone(property, environment);
            result.put(property.simpleName(), buildRestrictedFieldConfig(restricted.get()));
        }
        return result;
    }

    private static void errorIfDtoFieldOnlyNone(final SourceProperty property, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> dtoField = property.annotation(DTO_FIELD_FQN);

        if (dtoField.isEmpty()) {

            return;
        }
        final List<String> only = dtoField.get().enumArrayValue(ONLY_ATTR);

        if (only.isEmpty() || !only.contains(DTO_TARGET_NONE)) {

            return;
        }
        final String message = "@RestrictedField on '"
            + property.simpleName()
            + "' is forbidden when @DtoField(only = NONE) suppresses the field from every DTO surface;"
            + " remove @RestrictedField, or widen @DtoField.only so the field crosses the wire";
        environment.error(message, property);
    }

    private static RestrictedFieldConfig buildRestrictedFieldConfig(final SourceAnnotation restricted) {

        return new RestrictedFieldConfig(restricted.stringArrayValue(ROLES_ATTR),
            restricted.booleanValue(ON_READ_ATTR).orElse(true), restricted.booleanValue(ON_WRITE_ATTR).orElse(true),
            maskStrategy(restricted.enumValue(MASK_ATTR)));
    }

    private static CsrfMode csrfMode(final Optional<String> constant) {

        if (constant.isEmpty()) {

            return CsrfMode.DISABLED;
        }

        try {

            return CsrfMode.valueOf(constant.get());
        } catch (final IllegalArgumentException ignored) {

            return CsrfMode.DISABLED;
        }
    }

    private static MaskStrategy maskStrategy(final Optional<String> constant) {

        if (constant.isEmpty()) {

            return MaskStrategy.EXCLUDE;
        }

        try {

            return MaskStrategy.valueOf(constant.get());
        } catch (final IllegalArgumentException ignored) {

            return MaskStrategy.EXCLUDE;
        }
    }

    private static SecurityPreAuthConfig readPreAuth(final Optional<SourceAnnotation> preAuth) {

        if (preAuth.isEmpty()) {

            return SecurityPreAuthConfig.none();
        }
        final SourceAnnotation annotation = preAuth.get();
        return new SecurityPreAuthConfig(annotation.stringValue(FIND_BY_ID_ATTR).orElse(""),
            annotation.stringValue(FIND_ALL_ATTR).orElse(""), annotation.stringValue(SAVE_ATTR).orElse(""),
            annotation.stringValue(UPDATE_BY_ID_ATTR).orElse(""), annotation.stringValue(PATCH_BY_ID_ATTR).orElse(""),
            annotation.stringValue(DELETE_BY_ID_ATTR).orElse(""));
    }

    private static SecurityCorsConfig readCors(final Optional<SourceAnnotation> cors) {

        if (cors.isEmpty()) {

            return SecurityCorsConfig.inherit();
        }
        final SourceAnnotation annotation = cors.get();
        return new SecurityCorsConfig(annotation.stringArrayValue(ORIGINS_ATTR),
            annotation.stringArrayValue(METHODS_ATTR), annotation.stringArrayValue(HEADERS_ATTR),
            annotation.booleanValue(ALLOW_CREDENTIALS_ATTR).orElse(false));
    }

    private static void validateCors(
        final SourceType sourceType, final SourceEnvironment environment, final SecurityCorsConfig cors) {

        if (cors.hasInvalidCredentialsWildcardPair()) {

            final String message = "@Secured.cors: allowCredentials = true is forbidden when origins contains \"*\";"
                + " replace the wildcard with an explicit list of origins or drop allowCredentials";
            environment.error(message, sourceType);
        }
    }

    private static void warnIfRestrictedFieldsWithoutSecured(
        final SourceType sourceType, final Map<String, RestrictedFieldConfig> restrictedFields,
        final SourceEnvironment environment) {

        if (restrictedFields.isEmpty()) {

            return;
        }
        final String message = RESTRICTED_FIELD_PREFIX
            + restrictedFields.keySet()
            + " but the enclosing type does not carry @Secured;"
            + " add @Secured(fieldAccess = true) to enable per-field authorization";
        environment.note(message, sourceType);
    }

    private static void warnIfRestrictedFieldsWithoutFieldAccess(
        final SourceType sourceType, final Map<String, RestrictedFieldConfig> restrictedFields,
        final boolean fieldAccess, final SourceEnvironment environment) {

        if (restrictedFields.isEmpty() || fieldAccess) {

            return;
        }
        final String message = RESTRICTED_FIELD_PREFIX
            + restrictedFields.keySet()
            + " but @Secured(fieldAccess = false); set fieldAccess = true to enable per-field authorization";
        environment.note(message, sourceType);
    }
}
