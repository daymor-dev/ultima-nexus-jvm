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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChildrenEditing}: the names a parent's editor is generated and served under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditingTest {

    /** The package of the fixture types. */
    private static final String PACKAGE = "com.example";

    @Test
    void shouldServeTheEditorBelowTheParentsIdentifierInKebabCase() {

        assertThat(ChildrenEditing.restPath("checklistItems")).isEqualTo("/{id}/checklist-items-editor");
    }

    @Test
    void shouldServeItsOwnCollectionAtTheSamePath() {

        final ChildrenEditing editing = new ChildrenEditing("entries", ClassName.get(PACKAGE, "Journal"),
            ClassName.get(PACKAGE, "JournalModel"), ClassName.get("java.util", "UUID"));

        assertThat(editing.restPath()).isEqualTo("/{id}/entries-editor");
    }
}
