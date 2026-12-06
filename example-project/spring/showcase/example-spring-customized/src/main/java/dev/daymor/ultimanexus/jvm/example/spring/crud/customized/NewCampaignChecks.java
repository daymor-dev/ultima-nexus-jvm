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
 * created, and not when it is replaced — such as starting out with a budget
 * above zero.
 *
 * <p>
 * {@link Campaign} lists this group in
 * {@code @GenerateDto(createGroups = ...)}, so the generated create endpoint
 * validates its request body against it and the replace endpoint does not: an
 * edit may pause a running campaign by setting its budget to zero.
 * </p>
 *
 * {@snippet :
 *
 * public record Funding(@Positive(groups = NewCampaignChecks.class) Double budget) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    RevisionChecks
 * @since  0.9.0
 */
public interface NewCampaignChecks {
    // Marker interface: a Bean Validation group carries no members.
}
