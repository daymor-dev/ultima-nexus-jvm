/*
 * Copyright (C) 2026 daymor.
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

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFileTablesGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;

/**
 * Emits the bean publishing where an attachment's storage keys are recorded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AttachmentFileTablesFile {

    private AttachmentFileTablesFile() {

    }

    /**
     * Generates the bean of one attachment.
     *
     * @param  metadata      the owning entity.
     * @param  stem          the attachment's type-name stem.
     * @param  bucket        the bucket its files go to.
     * @param  fileTable     the table of its file rows.
     * @param  blobTable     the ledger of shared objects, or empty.
     * @param  processorName the processor name for the generated annotation.
     * @return               the generated file.
     */
    static JavaFile of(
        final EntityMetadata metadata, final String stem, final String bucket, final String fileTable,
        final String blobTable, final String processorName) {

        return new AttachmentFileTablesGenerator(AttachmentFileTablesGenerator.typeOf(metadata.packageName(), stem),
            stem, bucket, fileTable, blobTable, processorName, AttachmentShape.Tenancy.of(metadata)).generate();
    }
}
