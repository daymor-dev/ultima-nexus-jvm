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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the bean applying a child's own role rules to its ordered-children editor.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditorAuthorizerGeneratorTest {

    /** A save expression reading the caller only. */
    private static final String CALLER_ONLY = "!hasRole('SUSPENDED')";

    /** A save expression reading the child. */
    private static final String READS_ROW = "!#body.text.startsWith('Sealed')";

    /** The method checking each row. */
    private static final String AUTHORIZE_ROW = "authorizeRow";

    /** The generated write check joining the caller-only part. */
    private static final String WRITE_WITH_CALLER_PART
        = "@PreAuthorize(\"hasAnyRole('TASK_WRITER') and (!hasRole('SUSPENDED'))\")";

    /** The generated write check naming the write role only. */
    private static final String WRITE_ROLES_ONLY
        = "@PreAuthorize(\"hasAnyRole('TASK_WRITER')\")\n    public void authorizeWrite()";

    /** The generated row check. */
    private static final String ROW_METHOD = "public void authorizeRow(final CompanyEntity body)";

    @Test
    void shouldGenerateNothingWhenTheChildIsNotSecured() {

        assertThat(new ChildrenEditorAuthorizerGenerator(metadata(SecurityConfig.disabled()),
            ChildrenEditorTestFixtures.EDITING, GeneratorTestHelper.PROCESSOR_NAME).generate()).isEmpty();
        assertThat(ChildrenEditorAuthorizerGenerator.applies(metadata(SecurityConfig.disabled()))).isFalse();
    }

    @Test
    void shouldRequireTheChildsReadRolesOnTheReadAndItsWriteRolesOnTheWrite() {

        final String source = source(ChildrenEditorTestFixtures.secured(List.of(ChildrenEditorTestFixtures.USER_ROLE),
            List.of(ChildrenEditorTestFixtures.TASK_WRITER), SecurityPreAuthConfig.none()));

        assertThat(source).contains("@Component")
            .contains("public class DepartmentCompaniesChildrenAuthorizer")
            .contains("@PreAuthorize(\"hasAnyRole('USER')\")\n    public void authorizeRead()")
            .contains(WRITE_ROLES_ONLY)
            .doesNotContain(AUTHORIZE_ROW);
    }

    @Test
    void shouldRequireAuthenticationWhenTheChildIsSecuredWithoutRoles() {

        final String source
            = source(ChildrenEditorTestFixtures.secured(List.of(), List.of(), SecurityPreAuthConfig.none()));

        assertThat(source).contains("@PreAuthorize(\"isAuthenticated()\")\n    public void authorizeRead()")
            .contains("@PreAuthorize(\"isAuthenticated()\")\n    public void authorizeWrite()");
    }

    @Test
    void shouldJoinTheCallerOnlySaveExpressionToTheWriteRolesAndAskNoRowWhenGeneratingTheWriteCheck() {

        final String source = source(ChildrenEditorTestFixtures.secured(List.of(ChildrenEditorTestFixtures.USER_ROLE),
            List.of(ChildrenEditorTestFixtures.TASK_WRITER), save(CALLER_ONLY)));

        assertThat(source).contains(WRITE_WITH_CALLER_PART).doesNotContain(AUTHORIZE_ROW);
    }

    @Test
    void shouldCheckEachRowAgainstTheRowPartOfTheSaveExpression() {

        final String source = source(ChildrenEditorTestFixtures.secured(List.of(ChildrenEditorTestFixtures.USER_ROLE),
            List.of(ChildrenEditorTestFixtures.TASK_WRITER), save(CALLER_ONLY + " and " + READS_ROW)));

        assertThat(source).contains(WRITE_WITH_CALLER_PART)
            .contains("@PreAuthorize(\"!#body.text.startsWith('Sealed')\")")
            .contains(ROW_METHOD);
    }

    @Test
    void shouldReportWhetherTheAccessorMustCheckRows() {

        assertThat(ChildrenEditorAuthorizerGenerator
            .checksRows(metadata(ChildrenEditorTestFixtures.secured(List.of(), List.of(), save(READS_ROW))))).isTrue();
        assertThat(ChildrenEditorAuthorizerGenerator
            .checksRows(metadata(ChildrenEditorTestFixtures.secured(List.of(), List.of(), save(CALLER_ONLY)))))
            .isFalse();
        assertThat(ChildrenEditorAuthorizerGenerator.checksRows(
            metadata(ChildrenEditorTestFixtures.secured(List.of(), List.of(), SecurityPreAuthConfig.none()))))
            .isFalse();
        assertThat(ChildrenEditorAuthorizerGenerator.checksRows(metadata(SecurityConfig.disabled()))).isFalse();
    }

    private static SecurityPreAuthConfig save(final String expression) {

        return new SecurityPreAuthConfig("", "", expression, "", "", "");
    }

    private static EntityMetadata metadata(final SecurityConfig security) {

        return ChildrenEditorTestFixtures
            .child(ChildrenEditorTestFixtures.relationship(ChildrenEditorTestFixtures.EDITING), security);
    }

    private static String source(final SecurityConfig security) {

        final RelationshipDescriptor toParent
            = ChildrenEditorTestFixtures.relationship(ChildrenEditorTestFixtures.EDITING);

        return new ChildrenEditorAuthorizerGenerator(ChildrenEditorTestFixtures.child(toParent, security),
            ChildrenEditorTestFixtures.EDITING, GeneratorTestHelper.PROCESSOR_NAME).generate().orElseThrow().toString();
    }
}
