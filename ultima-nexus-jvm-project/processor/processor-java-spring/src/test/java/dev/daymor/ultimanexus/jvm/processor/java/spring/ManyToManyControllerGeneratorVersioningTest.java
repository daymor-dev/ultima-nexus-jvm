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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that {@link ManyToManyControllerGenerator} routes its
 * controller {@code @RequestMapping} through
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter}
 * by asserting the generated header carries the native Spring
 * {@code version} constraint when {@code @ApiMeta} declares a version
 * above 1.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ManyToManyControllerGeneratorVersioningTest {

    /** Adapter type used in the generator constructor. */
    private static final ClassName ADAPTER_TYPE
        = ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagInputAdapter");

    /** Join entity type used in the generator constructor. */
    private static final ClassName JOIN_ENTITY_TYPE
        = ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagEntity");

    /** Composite key type used in the generator constructor. */
    private static final ClassName COMPOSITE_KEY_TYPE
        = ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagKey");

    @Test
    void shouldEmitPlainRequestMappingWhenApiMetaDisabled() {

        final String source = generate(GeneratorTestHelper.metadata(CrudOperationSet.all()));

        assertThat(source).contains("@RequestMapping(\"/companies/{id}/tags\")");
    }

    @Test
    void shouldEmitNativeVersionConstraintForVersionAboveOne() {

        final EntityMetadata meta = GeneratorTestHelper.versionedMetadata(CrudOperationSet.all(), List.of(),
            new ApiMetaConfig.Versioning(2, false));

        final String source = generate(meta);

        assertThat(source).contains("version = \"2\"")
            .contains("value = \"/companies/{id}/tags\"")
            .doesNotContain("/v2/");
    }

    @Test
    void shouldMapUnderTheTargetsDeclaredPathWhenItDeclaresOne() {

        final String source = generate(GeneratorTestHelper.metadata(CrudOperationSet.all()), "/labels");

        assertThat(source).contains("@RequestMapping(\"/companies/{id}/labels\")");
    }

    private static String generate(final EntityMetadata ownerMeta) {

        return generate(ownerMeta, "/tags");
    }

    private static String generate(final EntityMetadata ownerMeta, final String targetPath) {

        final RelationshipDescriptor rel
            = RelationshipDescriptor
                .simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                    ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "TagEntity"),
                    ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "Tag"), "companies")
                .withTargetRestPath(targetPath);
        final JavaFile file = new ManyToManyControllerGenerator(ownerMeta, rel, ADAPTER_TYPE, JOIN_ENTITY_TYPE,
            COMPOSITE_KEY_TYPE, GeneratorTestHelper.PROCESSOR_NAME).generate();
        return file.toString();
    }
}
