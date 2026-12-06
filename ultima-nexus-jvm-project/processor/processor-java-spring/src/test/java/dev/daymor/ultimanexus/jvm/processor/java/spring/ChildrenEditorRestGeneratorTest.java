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

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the controller generated for a parent whose ordered children a client with no page of its own edits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditorRestGeneratorTest {

    /** The statement answering the editor. */
    private static final String RETURN_EDITOR = "return accessor.editor(id);";

    /** The statement storing the list. */
    private static final String REPLACE_CALL = "accessor.replace(id, rows);";

    @Test
    void shouldServeTheEditorUnderTheParentsPathWhenGeneratingTheController() {

        final String source = generator(SecurityConfig.disabled()).controller().toString();

        assertThat(source).contains("package com.example;")
            .contains("@RestController")
            .contains("@RequestMapping(\"/departments\")")
            .contains("public class DepartmentCompaniesChildrenEditorController")
            .contains("@GetMapping(\"/{id}/companies-editor\")")
            .contains("@PutMapping(\"/{id}/companies-editor\")")
            .contains("@PathVariable(\"id\") final UUID id");
    }

    @Test
    void shouldDelegateBothCallsToTheAccessorSoTheParentsRulesApplyWhenGeneratingTheController() {

        final String source = generator(SecurityConfig.disabled()).controller().toString();

        assertThat(source).contains("private final DepartmentCompaniesFrontendChildrenAccessor accessor;")
            .contains("public UiChildEditor editor(")
            .contains(RETURN_EDITOR)
            .contains("@RequestBody final List<UiChildRow> rows")
            .contains(REPLACE_CALL);
    }

    @Test
    void shouldReadTheStoredListBackAfterReplacingIt() {

        final String source = generator(SecurityConfig.disabled()).controller().toString();

        assertThat(source.indexOf(REPLACE_CALL)).isLessThan(source.lastIndexOf(RETURN_EDITOR));
    }

    @Test
    void shouldCarryNoAuthorizationOfItsOwnWhenTheChildIsSecured() {

        final String source
            = generator(ChildrenEditorTestFixtures.secured(List.of(ChildrenEditorTestFixtures.USER_ROLE),
                List.of(ChildrenEditorTestFixtures.TASK_WRITER), SecurityPreAuthConfig.none())).controller().toString();

        assertThat(source).doesNotContain("PreAuthorize");
    }

    @Test
    void shouldRefuseParentThatDeclaredNoEditor() {

        final RelationshipDescriptor toParent = ChildrenEditorTestFixtures.relationship(null);

        assertThatThrownBy(
            () -> new ChildrenEditorRestGenerator(ChildrenEditorTestFixtures.child(toParent, SecurityConfig.disabled()),
                toParent, GeneratorTestHelper.PROCESSOR_NAME))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static ChildrenEditorRestGenerator generator(final SecurityConfig security) {

        final RelationshipDescriptor toParent
            = ChildrenEditorTestFixtures.relationship(ChildrenEditorTestFixtures.EDITING);

        return new ChildrenEditorRestGenerator(ChildrenEditorTestFixtures.child(toParent, security), toParent,
            GeneratorTestHelper.PROCESSOR_NAME);
    }
}
