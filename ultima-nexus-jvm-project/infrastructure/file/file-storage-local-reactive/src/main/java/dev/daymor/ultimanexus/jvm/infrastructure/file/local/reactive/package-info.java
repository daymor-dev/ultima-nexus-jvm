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
 * Reactive local-filesystem file-storage backend.
 *
 * <p>
 * Provides
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive.ReactiveLocalFileStorage},
 * the default non-blocking {@code ReactiveFileStoragePort} backend. It streams
 * byte chunks to and from a {@code java.nio} directory tree through a
 * non-blocking {@code AsynchronousFileChannel}, so a WebFlux upload or download
 * never blocks the event loop. Reactor is confined to this package; every
 * method bridges to the neutral {@link java.util.concurrent.Flow.Publisher}
 * seam at the boundary, so the reactive ports the generated endpoints depend on
 * stay vendor-neutral.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive;

import org.jspecify.annotations.NullMarked;
