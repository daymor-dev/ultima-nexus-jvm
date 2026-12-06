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
 * The Spring Batch file-staging bridge — the {@code BatchFileResource} that
 * stages a batch import upload through the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort}
 * into a local readable resource, and exposes an upload-on-close writable
 * resource so a batch export writes to a staged file that is stored back
 * through the port when the writer closes its stream.
 *
 * <p>
 * This optional bridge is the only component that depends on both the batch
 * job backend and the file-storage contract, so either feature stays usable on
 * its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.file;

import org.jspecify.annotations.NullMarked;
