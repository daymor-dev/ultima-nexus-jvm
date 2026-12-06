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
 * Auto-configuration for the framework's file storage.
 *
 * <p>
 * Wires the default local-filesystem
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort}
 * from {@code ultima-nexus.file.*} and steps aside when the application
 * declares its own port, so a cloud object-store backend can take over
 * without touching generated code.
 * </p>
 *
 * <p>
 * When the ffmpeg image renderer is on the classpath it also registers it as the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort}
 * behind {@code @ImageRenditions} attachments, configured from
 * {@code ultima-nexus.file.image.ffmpeg.*}, again stepping aside for an
 * application-declared renderer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import org.jspecify.annotations.NullMarked;
