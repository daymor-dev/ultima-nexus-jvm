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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DbmlRenderer} covering table blocks, column
 * settings, and the foreign-key {@code Ref} lines.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DbmlRendererTest {

    /** The renderer under test. */
    private final DbmlRenderer renderer = new DbmlRenderer();

    @Test
    void shouldRenderTableBlock() {

        // Arrange, Act
        final String dbml = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(dbml).contains("Table companies {");
    }

    @Test
    void shouldMarkPrimaryKeyColumnSetting() {

        // Arrange, Act
        final String dbml = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(dbml).contains("id uuid [pk]");
    }

    @Test
    void shouldMarkNotNullColumnSetting() {

        // Arrange, Act
        final String dbml = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(dbml).contains("name varchar [not null]");
    }

    @Test
    void shouldEmitManyToOneRef() {

        // Arrange, Act
        final String dbml
            = renderer.render(List.of(SchemaModelFixtures.companyModel(), SchemaModelFixtures.departmentModel()));

        // Assert
        assertThat(dbml).contains("Ref: departments.company_id > companies.id");
    }

    @Test
    void shouldOmitRefWhenTargetTableIsNotRendered() {

        // Arrange — Department alone; Company table absent
        final String dbml = renderer.render(List.of(SchemaModelFixtures.departmentModel()));

        // Assert
        assertThat(dbml).doesNotContain("Ref:");
    }

    @Test
    void shouldEmitManyToManyRef() {

        // Arrange, Act
        final String dbml
            = renderer.render(List.of(SchemaModelFixtures.companyWithTagsModel(), SchemaModelFixtures.tagModel()));

        // Assert — between the primary keys: a join table holds the link, and companies has no tags_id
        assertThat(dbml).contains("Ref: companies.id <> tags.id").doesNotContain("tags_id");
    }
}
