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
 * Vendor-neutral resolution of the {@code @Bulk} annotation into
 * a generation-time {@code BulkConfig} record consumed by the
 * code generators that emit the bulk-write surface (the
 * {@code SAVE_ALL} / {@code UPDATE_ALL} / {@code PATCH_ALL} /
 * {@code DELETE_ALL_BY_ID} / {@code DELETE_ALL} body-driven
 * envelope endpoints and the {@code UPDATE_FILTERED} /
 * {@code PATCH_FILTERED} / {@code DELETE_FILTERED} predicate-driven
 * collection-path endpoints).
 *
 * <p>
 * Cascade-detection is computed from the user's own
 * {@code @Relationship} declarations (cascade families
 * {@code REMOVE} / {@code ALL} and {@code orphanRemoval = true}
 * on collection-valued relationships) so that the filtered-write
 * generators can pick the safe O(rows) load-then-mutate path
 * when JPA's {@code CriteriaUpdate} / {@code CriteriaDelete}
 * single-statement form would silently bypass cascade
 * processing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import org.jspecify.annotations.NullMarked;
