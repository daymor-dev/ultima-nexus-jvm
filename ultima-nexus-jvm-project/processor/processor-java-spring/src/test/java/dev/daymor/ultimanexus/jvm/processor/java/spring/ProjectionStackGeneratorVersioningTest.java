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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that {@link ProjectionStackGenerator} routes its
 * controller {@code @RequestMapping} through
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter}
 * by asserting the generated controller header carries the native
 * Spring {@code version} constraint when {@code @ApiMeta} declares a
 * version above 1.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProjectionStackGeneratorVersioningTest {

    /** Projection record type used across cases. */
    private static final ClassName PROJECTION_TYPE = ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanySummary");

    /** Collection segment used in the projection's read endpoints. */
    private static final String COLLECTION_SEGMENT = "summaries";

    /** By-id segment used in the projection's read-by-id endpoint. */
    private static final String BY_ID_SEGMENT = "summary";

    @Test
    void shouldEmitPlainRequestMappingWhenApiMetaDisabled() {

        final String controllerSource = generateControllerSource(GeneratorTestHelper.metadata(CrudOperationSet.all()));

        assertThat(controllerSource).contains("@RequestMapping(\"/companies\")");
    }

    @Test
    void shouldEmitNativeVersionConstraintForVersionAboveOne() {

        final EntityMetadata meta = GeneratorTestHelper.versionedMetadata(CrudOperationSet.all(), List.of(),
            new ApiMetaConfig.Versioning(2, false));

        final String controllerSource = generateControllerSource(meta);

        assertThat(controllerSource).contains("version = \"2\"")
            .contains("value = \"/companies\"")
            .doesNotContain("/v2/");
    }

    private static String generateControllerSource(final EntityMetadata meta) {

        final ProjectionDescriptor descriptor
            = new ProjectionDescriptor(PROJECTION_TYPE, COLLECTION_SEGMENT, BY_ID_SEGMENT, List.of(), Set.of());
        final List<JavaFile> files
            = new ProjectionStackGenerator(meta, descriptor, GeneratorTestHelper.PROCESSOR_NAME, false).generate();
        return files.get(files.size() - 1).toString();
    }
}
