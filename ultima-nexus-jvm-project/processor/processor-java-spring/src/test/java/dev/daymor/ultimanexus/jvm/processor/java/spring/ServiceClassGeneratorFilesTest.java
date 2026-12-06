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

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DeleteFileCascade;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the blocking service of an entity with {@code @StoreFile} attachments deletes the files with the row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceClassGeneratorFilesTest {

    /** The object store type, which only an entity with attachments injects. */
    private static final String FILE_PORT = "FileStoragePort";

    /** The seam an entity with attachments overrides. */
    private static final String SEAM = "cascadeDelete";

    @Test
    void shouldDeleteTheFilesWithTheRowWhenTheEntityHasAttachments() {

        // Arrange
        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

        // Act
        final String code = cascading(meta);

        // Assert
        assertThat(code).contains("private final FileStoragePort fileStoragePort;")
            .contains("private final CompanyAudioFileAttachments companyAudioFileAttachments;")
            .contains("public void cascadeDelete(final UUID id, final Runnable delete)")
            .contains("CascadingFileDelete.run(fileStoragePort, id,")
            .contains("List.of(companyAudioFileAttachments::detachAll)");
    }

    @Test
    void shouldInjectNoFileServiceWhenTheEntityHasNoAttachments() {

        // Arrange
        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

        // Act
        final String code = new ServiceClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();

        // Assert
        assertThat(code).doesNotContain(FILE_PORT).doesNotContain("FileAttachments").doesNotContain(SEAM);
    }

    @Test
    void shouldNotOverrideTheSeamWhenTheEntityCannotBeDeleted() {

        // Arrange
        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("FIND_BY_ID"));

        // Act
        final String code = cascading(meta);

        // Assert
        assertThat(code).doesNotContain(SEAM).doesNotContain(FILE_PORT);
    }

    private String cascading(final EntityMetadata meta) {

        final StoreFileConfigs attachments
            = StoreFileConfigs.of(new StoreFileConfig(true, "audio", "", "", List.of(), FileDisposition.AUTO));

        return DeleteFileCascade.of(meta, attachments)
            .applyTo(new ServiceClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate())
            .toString();
    }
}
