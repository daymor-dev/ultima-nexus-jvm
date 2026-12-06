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
 * Reactive S3-compatible cloud file-storage backend.
 *
 * <p>
 * Provides
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive.ReactiveS3FileStorage},
 * the non-blocking {@code ReactiveFileStoragePort} backend over the AWS SDK v2
 * async S3 client. It streams byte chunks up through
 * {@code AsyncRequestBody.fromPublisher} and down through
 * {@code AsyncResponseTransformer.toPublisher}, so a WebFlux transfer never
 * blocks the event loop, and bridges the SDK's {@code reactive-streams}
 * publisher to the neutral {@link java.util.concurrent.Flow.Publisher} seam. An
 * endpoint override and path-style access let the same backend speak to any
 * S3-compatible store, selected entirely by configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive;

import org.jspecify.annotations.NullMarked;
