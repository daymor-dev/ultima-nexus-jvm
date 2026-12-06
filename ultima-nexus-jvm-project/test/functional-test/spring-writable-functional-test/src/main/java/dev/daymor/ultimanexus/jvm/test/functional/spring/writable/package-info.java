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
 * Functional test interfaces for write endpoints.
 *
 * <p>
 * Provides {@link FTSaveTest}, {@link FTUpdateByIdTest},
 * {@link FTDeleteByIdTest}, {@link FTPatchByIdTest},
 * {@link FTBulkSaveTest}, {@link FTBulkUpdateTest},
 * {@link FTBulkPatchTest}, {@link FTBulkDeleteByIdsTest},
 * {@link FTOwnedBulkDeleteByIdsTest} (sharing
 * {@link FTBulkDeleteByIdsBaseTest}),
 * {@link FTFilteredUpdateTest}, {@link FTFilteredPatchTest} and
 * {@link FTFilteredDeleteTest} for end-to-end testing of the
 * POST, PUT, PATCH and DELETE endpoints emitted by the framework
 * — including the body-driven {@code /bulk} matrix and the
 * predicate-driven filtered-write surface.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import org.jspecify.annotations.NullMarked;
