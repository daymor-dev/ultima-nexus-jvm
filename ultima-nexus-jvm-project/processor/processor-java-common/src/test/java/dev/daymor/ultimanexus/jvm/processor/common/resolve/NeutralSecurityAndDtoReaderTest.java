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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceSecurityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the security and DTO readers consuming a language-neutral
 * declaration.
 *
 * <p>
 * These two readers carry the cross-attribute validation rules, so each case
 * asserts the resolved configuration and — where the combination is invalid —
 * that the diagnostic actually reached the environment.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralSecurityAndDtoReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The secured annotation's fully qualified name. */
    private static final String SECURED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** The restricted-field annotation's fully qualified name. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The DTO-field annotation's fully qualified name. */
    private static final String DTO_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoField";

    /** The CORS annotation's fully qualified name. */
    private static final String CORS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Cors";

    /** The pre-authorize annotation's fully qualified name. */
    private static final String PRE_AUTH_FQN = "dev.daymor.ultimanexus.jvm.annotation.PreAuth";

    /** The DTO-generation annotation's fully qualified name. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The DTO-naming annotation's fully qualified name. */
    private static final String DTO_NAMING_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoNaming";

    /** A representative property name. */
    private static final String SECRET = "secret";

    /** A representative role. */
    private static final String ADMIN = "ADMIN";

    /** The string type used by the fake properties. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The attribute naming the per-field roles. */
    private static final String ROLES_ATTR = "roles";

    /** The attribute enabling per-field access control. */
    private static final String FIELD_ACCESS_ATTR = "fieldAccess";

    /** A second representative role. */
    private static final String USER = "USER";

    /** A representative read-side authorization expression. */
    private static final String USER_EXPRESSION = "hasRole('USER')";

    /** A representative write-side authorization expression. */
    private static final String ADMIN_EXPRESSION = "hasRole('ADMIN')";

    /** The attribute naming the permitted CORS origins. */
    private static final String ORIGINS_ATTR = "origins";

    /** The attribute toggling CORS credential support. */
    private static final String ALLOW_CREDENTIALS_ATTR = "allowCredentials";

    /** The attribute carrying the nested CORS declaration. */
    private static final String CORS_ATTR = "cors";

    /** A representative permitted origin. */
    private static final String ORIGIN = "https://example.com";

    /** A representative HTTP method. */
    private static final String POST_METHOD = "POST";

    /** The DTO target suppressing a field from every surface. */
    private static final String TARGET_NONE = "NONE";

    /** A representative user-supplied response class. */
    private static final String RESPONSE_CLASS = "com.example.VoucherResponse";

    private static FakeSourceType plainType(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldResolveSecurityDisabledWhenSecuredAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final SecurityConfig config = SourceSecurityConfigReader.read(plainType(), environment);

        assertThat(config.enabled()).isFalse();
        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldReadRoleMatrixWhenSecuredPresent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation secured = FakeSourceAnnotation.of(SECURED_FQN)
            .with("readRoles", List.of(USER, ADMIN))
            .with("writeRoles", List.of(ADMIN))
            .with("csrf", "COOKIE");

        final SecurityConfig config = SourceSecurityConfigReader.read(plainType(secured), environment);

        assertThat(config.enabled()).isTrue();
        assertThat(config.roleMatrix().readRoles()).containsExactly(USER, ADMIN);
        assertThat(config.roleMatrix().writeRoles()).containsExactly(ADMIN);
        assertThat(config.roleMatrix().deleteRoles()).isEmpty();
        assertThat(config.csrfMode()).isEqualTo(CsrfMode.COOKIE);
    }

    @Test
    void shouldDefaultCsrfToDisabledWhenAttributeUnset() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final SecurityConfig config
            = SourceSecurityConfigReader.read(plainType(FakeSourceAnnotation.of(SECURED_FQN)), environment);

        assertThat(config.csrfMode()).isEqualTo(CsrfMode.DISABLED);
        assertThat(config.cors().origins()).isEmpty();
        assertThat(config.preAuth().findById()).isEmpty();
    }

    @Test
    void shouldReadNestedPreAuthAndCorsWhenWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation preAuth
            = FakeSourceAnnotation.of(PRE_AUTH_FQN).with("findById", USER_EXPRESSION).with("save", ADMIN_EXPRESSION);
        final FakeSourceAnnotation cors = FakeSourceAnnotation.of(CORS_FQN)
            .with(ORIGINS_ATTR, List.of(ORIGIN))
            .with("methods", List.of("GET", POST_METHOD));
        final FakeSourceAnnotation secured
            = FakeSourceAnnotation.of(SECURED_FQN).with("preAuthorize", preAuth).with(CORS_ATTR, cors);

        final SecurityConfig config = SourceSecurityConfigReader.read(plainType(secured), environment);

        assertThat(config.preAuth().findById()).isEqualTo(USER_EXPRESSION);
        assertThat(config.preAuth().save()).isEqualTo(ADMIN_EXPRESSION);
        assertThat(config.preAuth().findAll()).isEmpty();
        assertThat(config.cors().origins()).containsExactly(ORIGIN);
        assertThat(config.cors().methods()).containsExactly("GET", POST_METHOD);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportErrorWhenCorsPairsWildcardOriginWithCredentials() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation cors
            = FakeSourceAnnotation.of(CORS_FQN).with(ORIGINS_ATTR, List.of("*")).with(ALLOW_CREDENTIALS_ATTR, true);
        final FakeSourceAnnotation secured = FakeSourceAnnotation.of(SECURED_FQN).with(CORS_ATTR, cors);

        SourceSecurityConfigReader.read(plainType(secured), environment);

        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains(ALLOW_CREDENTIALS_ATTR);
    }

    @Test
    void shouldReadRestrictedFieldsInDeclarationOrder() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceProperty restricted = FakeSourceProperty.of(SECRET, STRING_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN)
                .with(ROLES_ATTR, List.of(ADMIN))
                .with("mask", "LAST_FOUR"));
        final FakeSourceProperty plain = FakeSourceProperty.of("code", STRING_TYPE);
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.RECORD, List.of(restricted, plain), List.of())
                .withAnnotation(FakeSourceAnnotation.of(SECURED_FQN).with(FIELD_ACCESS_ATTR, true));

        final SecurityConfig config = SourceSecurityConfigReader.read(type, environment);

        assertThat(config.restrictedFields()).containsOnlyKeys(SECRET);
        assertThat(config.restrictedFields().get(SECRET).roles()).containsExactly(ADMIN);
        assertThat(config.restrictedFields().get(SECRET).mask()).isEqualTo(MaskStrategy.LAST_FOUR);
        assertThat(config.restrictedFields().get(SECRET).onRead()).isTrue();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldNoteWhenRestrictedFieldDeclaredWithoutSecured() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceProperty restricted
            = FakeSourceProperty.of(SECRET, STRING_TYPE).withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN));
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.RECORD, List.of(restricted), List.of());

        final SecurityConfig config = SourceSecurityConfigReader.read(type, environment);

        assertThat(config.enabled()).isFalse();
        assertThat(environment.recorded().notes()).hasSize(1);
        assertThat(environment.recorded().notes().getFirst()).contains("does not carry @Secured");
    }

    @Test
    void shouldNoteWhenRestrictedFieldDeclaredWithoutFieldAccess() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceProperty restricted
            = FakeSourceProperty.of(SECRET, STRING_TYPE).withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN));
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.RECORD, List.of(restricted), List.of())
                .withAnnotation(FakeSourceAnnotation.of(SECURED_FQN));

        SourceSecurityConfigReader.read(type, environment);

        assertThat(environment.recorded().notes()).hasSize(1);
        assertThat(environment.recorded().notes().getFirst()).contains("fieldAccess = false");
    }

    @Test
    void shouldErrorWhenRestrictedFieldIsSuppressedFromEveryDto() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceProperty restricted = FakeSourceProperty.of(SECRET, STRING_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN))
            .withAnnotation(FakeSourceAnnotation.of(DTO_FIELD_FQN).with("only", List.of(TARGET_NONE)));
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.RECORD, List.of(restricted), List.of())
                .withAnnotation(FakeSourceAnnotation.of(SECURED_FQN).with(FIELD_ACCESS_ATTR, true));

        SourceSecurityConfigReader.read(type, environment);

        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains("@DtoField(only = NONE)");
    }

    @Test
    void shouldResolveDefaultDtoConfigWhenAnnotationAbsent() {

        final DtoConfig config = SourceDtoConfigReader.read(plainType());

        assertThat(config).isEqualTo(DtoConfig.DEFAULT);
    }

    @Test
    void shouldReadDtoModeWhenWritten() {

        final FakeSourceAnnotation generate = FakeSourceAnnotation.of(GENERATE_DTO_FQN).with("mode", TARGET_NONE);

        final DtoConfig config = SourceDtoConfigReader.read(plainType(generate));

        assertThat(config.mode()).isEqualTo(DtoConfig.Mode.NONE);
    }

    @Test
    void shouldTreatVoidUserClassAsUnset() {

        final FakeSourceAnnotation generate = FakeSourceAnnotation.of(GENERATE_DTO_FQN)
            .with("request", "java.lang.Void")
            .with("response", RESPONSE_CLASS);

        final DtoConfig config = SourceDtoConfigReader.read(plainType(generate));

        assertThat(config.userClasses().request()).isEmpty();
        assertThat(config.userClasses().response()).isEqualTo(RESPONSE_CLASS);
    }

    @Test
    void shouldResolveDefaultNamingWhenAnnotationAbsent() {

        final DtoNamingConfig naming = SourceDtoConfigReader.readNaming(plainType());

        assertThat(naming).isEqualTo(DtoNamingConfig.DEFAULT);
    }

    @Test
    void shouldKeepDefaultSuffixWhenAttributeLeftEmpty() {

        final FakeSourceAnnotation dtoNaming
            = FakeSourceAnnotation.of(DTO_NAMING_FQN).with("requestSuffix", "").with("responseSuffix", "Out");

        final DtoNamingConfig naming = SourceDtoConfigReader.readNaming(plainType(dtoNaming));

        assertThat(naming.suffixes().request()).isEqualTo(DtoNamingConfig.Suffixes.DEFAULT.request());
        assertThat(naming.suffixes().response()).isEqualTo("Out");
    }

    @Test
    void shouldHonourExplicitlyEmptyPackageOverride() {

        final FakeSourceAnnotation dtoNaming = FakeSourceAnnotation.of(DTO_NAMING_FQN).with("dtoPackage", "");

        final DtoNamingConfig naming = SourceDtoConfigReader.readNaming(plainType(dtoNaming));

        assertThat(naming.packages().dto()).isEmpty();
        assertThat(naming.packages().entity()).isEqualTo(DtoNamingConfig.Packages.DEFAULT.entity());
    }
}
