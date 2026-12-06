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

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that {@link SubResourceControllerGenerator} routes its
 * controller {@code @RequestMapping} through
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter}
 * by asserting the generated class header carries the native Spring
 * {@code version} constraint for a version above 1, the plain mapping
 * for the baseline version, and the explicit
 * {@code produces=}/{@code consumes=} overrides when
 * {@link ApiMetaConfig.ContentTypes} supplies vendor media types.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubResourceControllerGeneratorVersioningTest {

    /** Parent path that prefixes the sub-resource URL. */
    private static final String PARENT_PATH = "/parents";

    /** Field name used for the {@code @ManyToOne} back-reference. */
    private static final String PARENT_FIELD = "parent";

    /** Un-versioned sub-resource controller path (used by two cases). */
    private static final String PLAIN_MAPPING = "@RequestMapping(\"/parents/{parentId}/companies\")";

    /** Native Spring API-version constraint expected for version 2 (used by two cases). */
    private static final String VERSION_TWO = "version = \"2\"";

    @Test
    void shouldEmitPlainRequestMappingWhenApiMetaDisabled() {

        final String source = generate(ApiMetaConfig.disabled());

        assertThat(source).contains(PLAIN_MAPPING);
    }

    @Test
    void shouldEmitNativeVersionConstraintForVersionAboveOne() {

        final String source = generateVersioned(new ApiMetaConfig.Versioning(2, false));

        assertThat(source).contains(VERSION_TWO)
            .contains("value = \"/parents/{parentId}/companies\"")
            .doesNotContain("/v2/");
    }

    @Test
    void shouldOmitVersionConstraintForVersionOne() {

        final String source = generateVersioned(new ApiMetaConfig.Versioning(1, false));

        assertThat(source).contains(PLAIN_MAPPING).doesNotContain("version = ").doesNotContain("/v1/");
    }

    @Test
    void shouldEmitProducesAtClassLevelAndPerMethodConsumesWhenContentTypesOverridden() {

        final String vendorMediaType = "application/vnd.acme.v2+json";
        final String source = generate(GeneratorTestHelper.versionedMetadata(CrudOperationSet.all(),
            List.of(propertyForParentRef()), new ApiMetaConfig.Versioning(2, false),
            new ApiMetaConfig.ContentTypes(List.of(vendorMediaType), List.of(vendorMediaType))));

        assertThat(source).contains("produces = {\"application/vnd.acme.v2+json\"}")
            .contains("consumes = {\"application/vnd.acme.v2+json\"}")
            .contains("@PostMapping(")
            .contains(VERSION_TWO)
            .doesNotContain("@GetMapping(consumes")
            .doesNotContain("@RequestMapping(\n        value = \"/parents/{parentId}/companies\",\n        consumes");
    }

    private static String generateVersioned(final ApiMetaConfig.Versioning versioning) {

        return generate(versionedMeta(versioning));
    }

    private static String generate(final ApiMetaConfig apiMeta) {

        return generate(staticChildMeta(apiMeta));
    }

    private static String generate(final EntityMetadata childMeta) {

        final RelationshipDescriptor rel = GeneratorTestHelper.manyToOneProperty(PARENT_FIELD, true).relationship();
        final JavaFile file
            = new SubResourceControllerGenerator(childMeta, rel, PARENT_PATH, GeneratorTestHelper.PROCESSOR_NAME,
                new SubResourceEndpoints(true, false, true), rel.targetEntityType()).generate();
        return file.toString();
    }

    private static EntityMetadata versionedMeta(final ApiMetaConfig.Versioning versioning) {

        return GeneratorTestHelper.versionedMetadata(CrudOperationSet.all(), List.of(propertyForParentRef()),
            versioning);
    }

    private static EntityMetadata staticChildMeta(final ApiMetaConfig apiMeta) {

        if (apiMeta.enabled()) {

            throw new IllegalArgumentException("use versionedMeta(...) when @ApiMeta is enabled");
        }
        return GeneratorTestHelper.metadata(CrudOperationSet.all(), List.of(propertyForParentRef()), SourceKind.RECORD);
    }

    private static PropertyDescriptor propertyForParentRef() {

        return GeneratorTestHelper.manyToOneProperty(PARENT_FIELD, true);
    }
}
