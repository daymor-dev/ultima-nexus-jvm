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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

/**
 * Validation group of the rules a {@link Campaign} must satisfy when it is
 * replaced, and not when it is created — such as saying why it changed.
 *
 * <p>
 * {@link Campaign} lists this group in
 * {@code @GenerateDto(replaceGroups = ...)}, so the generated replace endpoint
 * validates its request body against it and the create endpoint does not: a
 * new campaign has no revision to explain.
 * </p>
 *
 * {@snippet :
 *
 * public record Revision(@NotBlank(groups = RevisionChecks.class) String revisionNote) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    NewCampaignChecks
 * @since  0.9.0
 */
public interface RevisionChecks {
    // Marker interface: a Bean Validation group carries no members.
}
