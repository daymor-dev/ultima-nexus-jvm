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

/**
 * Vendor-neutral file-storage contracts.
 *
 * <p>
 * Defines the framework-agnostic object-storage surface the infrastructure
 * layer implements and the generated multipart endpoints call:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort}
 * (the store / retrieve / delete seam),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest}
 * (the streamed upload carrier),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileRef}
 * (the stored-object handle),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileContent}
 * (the streamed download carrier), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException}
 * (the neutral failure). Content crosses the seam as an
 * {@link java.io.InputStream}, never a byte array, so a large file never
 * materializes in the heap. No type here depends on Spring or any concrete
 * object store, so an upload can be fulfilled by the local filesystem today
 * and an S3-compatible cloud store later with no change to the core or the
 * generated endpoints.
 * </p>
 *
 * <p>
 * The package also defines the non-blocking twin of the seam for the reactive
 * (WebFlux) stack:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort}
 * with its
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent}
 * carriers. Every reactive method returns a
 * {@link java.util.concurrent.Flow.Publisher} and content crosses as a
 * {@code Flow.Publisher} of {@link java.nio.ByteBuffer} chunks, so a large file
 * streams without buffering and without blocking a thread — the reactive
 * counterpart to the blocking {@code InputStream} seam.
 * </p>
 *
 * <p>
 * Server-computed attachments meet the generated upload path through two SPIs an attachment names in
 * its declaration: a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileContentInspector} checks an
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile} before anything is stored,
 * and a {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileDerivation} computes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile}s of a derived attachment
 * from it. {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileWrites} and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentWriteLog} record what one
 * operation wrote, so a failure part-way takes every write back.
 * </p>
 *
 * <p>
 * The commonest derivation, resized copies of an image, is generated rather than written: it hands an
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec} — the aspect, sizes,
 * format and quality an attachment declares — to the deployment's
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort}, which decodes the
 * upload and encodes one rendition per size.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.file;

import org.jspecify.annotations.NullMarked;
