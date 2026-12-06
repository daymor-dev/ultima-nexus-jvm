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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

/**
 * Bean Validation group of the constraints a create checks on top of the
 * default ones.
 *
 * <p>
 * A field the client must supply and the row cannot store without — a
 * non-null value no server-side step fills in — is required when the entity
 * is created, but not when it is replaced: a replacement that omits the field
 * keeps the stored value. The generated request types therefore carry
 * {@code @NotNull(groups = RequiredOnCreate.class)} on each such field, and
 * every create endpoint validates its body with this group as well as the
 * default one, so a create missing the field answers {@code 400} with the
 * field named in the problem response instead of failing at the database.
 * </p>
 *
 * <p>
 * The group is a plain marker: it carries no dependency, so the application
 * layer can name it without reaching for the validation API.
 * </p>
 *
 * {@snippet :
 *
 * public record CompanyRequest(@NotNull(groups = RequiredOnCreate.class) String name) {}
 *
 * @PostMapping
 * public ResponseEntity<?> save(@Validated({
 *     Default.class, RequiredOnCreate.class
 * }) @RequestBody CompanyRequest body) {
 *
 *     return getInputAdapterSave().save(body);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface RequiredOnCreate {
    // Marker group, validated only by create endpoints.
}
