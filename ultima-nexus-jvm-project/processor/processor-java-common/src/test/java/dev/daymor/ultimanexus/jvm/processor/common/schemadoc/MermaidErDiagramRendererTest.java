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
 * Unit tests for {@link MermaidErDiagramRenderer} covering entity
 * blocks, key markers, crow's-foot connectors, and dangling-reference
 * suppression.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MermaidErDiagramRendererTest {

    /** The renderer under test. */
    private final MermaidErDiagramRenderer renderer = new MermaidErDiagramRenderer();

    @Test
    void shouldStartWithErDiagramDirective() {

        // Arrange, Act
        final String diagram = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(diagram).startsWith("erDiagram");
    }

    @Test
    void shouldRenderEntityBlockWithUpperCaseToken() {

        // Arrange, Act
        final String diagram = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(diagram).contains("COMPANY {");
    }

    @Test
    void shouldMarkPrimaryKeyColumn() {

        // Arrange, Act
        final String diagram = renderer.render(List.of(SchemaModelFixtures.companyModel()));

        // Assert
        assertThat(diagram).contains("uuid id PK");
    }

    @Test
    void shouldMarkForeignKeyColumn() {

        // Arrange, Act
        final String diagram
            = renderer.render(List.of(SchemaModelFixtures.companyModel(), SchemaModelFixtures.departmentModel()));

        // Assert
        assertThat(diagram).contains("uuid company_id FK");
    }

    @Test
    void shouldRenderManyToOneCrowsFootConnectorForOptionalRelationship() {

        // Arrange, Act
        final String diagram
            = renderer.render(List.of(SchemaModelFixtures.companyModel(), SchemaModelFixtures.departmentModel()));

        // Assert
        assertThat(diagram).contains("DEPARTMENT }o--|| COMPANY : company");
    }

    @Test
    void shouldOmitRelationshipWhenTargetEntityIsNotRendered() {

        // Arrange — render Department alone; Company is absent
        final String diagram = renderer.render(List.of(SchemaModelFixtures.departmentModel()));

        // Assert
        assertThat(diagram).doesNotContain("COMPANY : company");
    }

    @Test
    void shouldRenderManyToManyConnector() {

        // Arrange, Act
        final String diagram
            = renderer.render(List.of(SchemaModelFixtures.companyWithTagsModel(), SchemaModelFixtures.tagModel()));

        // Assert
        assertThat(diagram).contains("COMPANY }o--o{ TAG : tags");
    }
}
