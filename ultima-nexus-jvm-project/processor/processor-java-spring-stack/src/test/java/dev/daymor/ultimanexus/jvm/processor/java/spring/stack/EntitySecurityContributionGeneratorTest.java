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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntitySecurityContributionGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntitySecurityContributionGeneratorTest {

    /** Test package for the generated bean. */
    private static final String PACKAGE = "com.example";

    /** Test entity simple name. */
    private static final String ENTITY = "Widget";

    /** Test REST base path. */
    private static final String BASE_PATH = "/widgets";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    /** Role constant. */
    private static final String ADMIN = "ADMIN";

    /** The history read role. */
    private static final String AUDITOR = "AUDITOR";

    /** The interface every generated contribution implements. */
    private static final String IMPLEMENTS = "implements EntitySecurityContribution";

    /** The start of the emitted rules expression. */
    private static final String RULES_CALL = "new SecurityContributionRules(";

    /** The end of the emitted rules expression after the delete role {@code OPS}. */
    private static final String OPS_CLOSE = "OPS\"), true)";

    /** Role constant. */
    private static final String USER = "USER";

    /** Shared prefix for emitted role-list literals — {@code List.of("}. */
    private static final String LIST_OF_PREFIX = "List.of(\"";

    /** Shared separator between two emitted role-list literals on the same constructor line. */
    private static final String LIST_OF_SEPARATOR = "\"), List.of(\"";

    private static SecurityConfig configWith(final SecurityRoleMatrix matrix) {

        return new SecurityConfig(true, matrix, SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED,
            SecurityCorsConfig.inherit(), Map.of());
    }

    @Test
    void shouldEmitContributionBeanForBareSecured() {

        final JavaFile file = EntitySecurityContributionGenerator.generate(PACKAGE, ENTITY, BASE_PATH,
            SecurityConfig.bare(), PROCESSOR);

        final String code = file.toString();
        assertThat(code).contains("@Component")
            .contains("public final class WidgetEntitySecurityContribution")
            .contains(IMPLEMENTS)
            .contains("return \"Widget\"")
            .contains("return \"/widgets\"")
            .contains(RULES_CALL + "List.of(), List.of(), List.of(), true)");
    }

    @Test
    void shouldEmitContributionBeanWithWriteRolesOnly() {

        final SecurityConfig config = configWith(new SecurityRoleMatrix(List.of(), List.of(ADMIN), List.of()));

        final JavaFile file
            = EntitySecurityContributionGenerator.generate(PACKAGE, ENTITY, BASE_PATH, config, PROCESSOR);

        final String code = file.toString();
        assertThat(code)
            .contains(RULES_CALL + "List.of(), " + LIST_OF_PREFIX + ADMIN + LIST_OF_SEPARATOR + ADMIN + "\"), true)");
    }

    @Test
    void shouldEmitContributionBeanWithExplicitDeleteRoles() {

        final SecurityConfig config = configWith(new SecurityRoleMatrix(List.of(USER), List.of(ADMIN), List.of("OPS")));

        final JavaFile file
            = EntitySecurityContributionGenerator.generate(PACKAGE, ENTITY, BASE_PATH, config, PROCESSOR);

        final String code = file.toString();
        assertThat(code)
            .contains(RULES_CALL + LIST_OF_PREFIX + USER + LIST_OF_SEPARATOR + ADMIN + LIST_OF_SEPARATOR + OPS_CLOSE);
    }

    @Test
    void shouldEmitContributionBeanWithMultipleRolesPerCategory() {

        final SecurityConfig config
            = configWith(new SecurityRoleMatrix(List.of(USER, "VIEWER"), List.of(ADMIN, "OPS"), List.of()));

        final JavaFile file
            = EntitySecurityContributionGenerator.generate(PACKAGE, ENTITY, BASE_PATH, config, PROCESSOR);

        final String code = file.toString();
        assertThat(code).contains(LIST_OF_PREFIX + USER + "\", \"VIEWER\")")
            .contains(LIST_OF_PREFIX + ADMIN + "\", \"OPS\")");
    }

    @Test
    void shouldEmitHistoryContributionOnTheHistorySubPathWithTheHistoryReadRoles() {

        final SecurityConfig config = configWith(new SecurityRoleMatrix(List.of(USER), List.of(ADMIN), List.of("OPS")));

        final JavaFile file = EntitySecurityContributionGenerator.generateHistory(PACKAGE, ENTITY, BASE_PATH, config,
            List.of(AUDITOR), PROCESSOR);

        assertThat(file.toString()).contains("public final class WidgetHistorySecurityContribution")
            .contains(IMPLEMENTS)
            .contains("return \"Widget.history\"")
            .contains("return \"/widgets/*/history\"")
            .contains(
                RULES_CALL + LIST_OF_PREFIX + AUDITOR + LIST_OF_SEPARATOR + ADMIN + LIST_OF_SEPARATOR + OPS_CLOSE);
    }

    @Test
    void shouldEmitHistoryContributionForAnEntityWithoutRoleMatrix() {

        final JavaFile file = EntitySecurityContributionGenerator.generateHistory(PACKAGE, ENTITY, BASE_PATH,
            SecurityConfig.disabled(), List.of(ADMIN), PROCESSOR);

        assertThat(file.toString()).contains(RULES_CALL + LIST_OF_PREFIX + ADMIN + "\"), List.of(), List.of(), true)");
    }
}
