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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral projection reader, including its cross-type lookup.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceProjectionConfigReaderTest {

    /** The FQN of the annotation listing the projections. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The attribute listing the projection types. */
    private static final String PROJECTIONS_ATTR = "projections";

    /** The package the probes declare their types in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity the probes project from. */
    private static final String TASK = "Task";

    /** The qualified name of the projection the probes resolve. */
    private static final String SUMMARY_FQN = "com.example.TaskSummary";

    /** The scalar property both the entity and the projection carry. */
    private static final String DESCRIPTION = "description";

    private static EntityMetadata taskMetadata() {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final PropertyDescriptor description
            = new PropertyDescriptor(DESCRIPTION, TypeName.get(String.class), List.of(), false, false, false, null);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, TASK, ClassName.get(PACKAGE_NAME, TASK), ClassName.get(PACKAGE_NAME, TASK + "Entity"))
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/tasks")
            .persistence("tasks", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(description), List.of())
            .build();
    }

    private static FakeSourceType taskType() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + TASK, SourceShape.RECORD, List.of("id"), List.of());
    }

    private static FakeSourceType summaryProjection() {

        return FakeSourceType.of(SUMMARY_FQN, SourceShape.RECORD, List.of(DESCRIPTION), List.of());
    }

    @Test
    @DisplayName("Should report disabled when the annotation lists no projection")
    void shouldReportDisabledWhenNoProjectionListed() {

        // Arrange
        final FakeSourceType entity = taskType().withAnnotation(FakeSourceAnnotation.of(QUERYABLE_FQN));

        // Act
        final ProjectionConfig result
            = SourceProjectionConfigReader.read(entity, taskMetadata(), new FakeSourceEnvironment());

        // Assert
        assertThat(result.enabled()).isFalse();
    }

    @Test
    @DisplayName("Should resolve a listed projection through cross-type lookup")
    void shouldResolveListedProjectionThroughLookup() {

        // Arrange
        final FakeSourceType entity = taskType()
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE_FQN).with(PROJECTIONS_ATTR, List.of(SUMMARY_FQN)));
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder().withType(summaryProjection()).build();

        // Act
        final ProjectionConfig result = SourceProjectionConfigReader.read(entity, taskMetadata(), environment);

        // Assert
        assertThat(result.projections()).hasSize(1);
        assertThat(result.projections().getFirst().projectionType())
            .isEqualTo(ClassName.get(PACKAGE_NAME, "TaskSummary"));
    }

    @Test
    @DisplayName("Should read the projection's components as its columns")
    void shouldReadProjectionComponentsAsColumns() {

        // Arrange
        final FakeSourceType entity = taskType()
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE_FQN).with(PROJECTIONS_ATTR, List.of(SUMMARY_FQN)));
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder().withType(summaryProjection()).build();

        // Act
        final ProjectionConfig result = SourceProjectionConfigReader.read(entity, taskMetadata(), environment);

        // Assert
        assertThat(result.projections().getFirst().columns()).extracting(ProjectionColumn::componentName)
            .containsExactly(DESCRIPTION);
    }

    @Test
    @DisplayName("Should skip a projection whose type does not resolve")
    void shouldSkipProjectionThatDoesNotResolve() {

        // Arrange
        final FakeSourceType entity = taskType()
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE_FQN).with(PROJECTIONS_ATTR, List.of(SUMMARY_FQN)));

        // Act
        final ProjectionConfig result
            = SourceProjectionConfigReader.read(entity, taskMetadata(), new FakeSourceEnvironment());

        // Assert
        assertThat(result.projections()).isEmpty();
    }
}
