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
 * Functional test interfaces for {@code @StoreFile} attachment sub-resources.
 *
 * <p>
 * Provides {@link FTStoreFileTest} — a default test asserting that the three
 * generated attachment endpoints round-trip a file over real HTTP: a multipart
 * upload returns a file id, a download streams the exact bytes back with the
 * original filename in the {@code Content-Disposition} header, and a delete
 * hides the file so a subsequent download is {@code 404}. The bytes cross the
 * vendor-neutral file-storage seam while only the metadata row persists.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.storefile;

import org.jspecify.annotations.NullMarked;
