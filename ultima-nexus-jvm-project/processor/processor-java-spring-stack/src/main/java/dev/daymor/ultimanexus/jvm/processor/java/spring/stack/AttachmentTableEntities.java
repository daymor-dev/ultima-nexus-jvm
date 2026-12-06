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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.BlobEntityGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.CurrentUploadEntityGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;

/**
 * The JPA mappings of the tables an attachment keeps beside its file table: the one naming each owner's current
 * upload and the ledger of the objects deduplicated files share.
 *
 * <p>
 * Neither table is read through its entity: the generated repository and the ledger write them with plain SQL.
 * The entities exist so that an application whose schema Hibernate creates from its mappings gets the tables, as
 * one running the generated migrations does.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> entities = AttachmentTableEntities.of(metadata, "RecordingAudio", shape, processorName);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStorageCoordinator
 * @since  0.9.0
 */
final class AttachmentTableEntities {

    private AttachmentTableEntities() {

        // Not instantiable
    }

    /**
     * Generates the mappings the attachment needs.
     *
     * @param  metadata      the owning entity.
     * @param  stem          the attachment's type-name stem.
     * @param  shape         the attachment's shape, naming the tables it keeps.
     * @param  processorName the processor name written to {@code @Generated}.
     * @return               the mappings; empty when the attachment keeps neither table.
     */
    static List<JavaFile> of(
        final EntityMetadata metadata, final String stem, final AttachmentShape shape, final String processorName) {

        final List<JavaFile> files = new ArrayList<>();

        if (shape.keepsCurrent()) {

            files.add(new CurrentUploadEntityGenerator(metadata.packageName(), stem, metadata.boxedIdType(),
                shape.currentTable(), processorName).generate());
        }

        if (shape.deduplicated()) {

            files.add(new BlobEntityGenerator(metadata.packageName(), stem, shape.blobTable(), processorName,
                shape.tenancy() == AttachmentShape.Tenancy.ROW_LEVEL).generate());
        }

        return List.copyOf(files);
    }
}
