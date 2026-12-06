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
 * Generators for the {@code @StoreFile} file sub-resource: the Spring Data
 * repository and the multipart / streaming sub-resource controller that
 * expose an entity's attachments over
 * {@code POST}/{@code GET}/{@code DELETE} {@code /{id}/files} endpoints,
 * backed by the vendor-neutral
 * {@code dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import org.jspecify.annotations.NullMarked;
