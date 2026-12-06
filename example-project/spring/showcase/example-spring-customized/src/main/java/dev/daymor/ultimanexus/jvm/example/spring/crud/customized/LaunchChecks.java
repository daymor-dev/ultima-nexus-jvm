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
 * Validation group of the rules a {@link Campaign} must satisfy only once it
 * goes live, such as having a landing page to send visitors to.
 *
 * <p>
 * {@link Campaign} deliberately leaves this group out of
 * {@code @GenerateDto(validationGroups = ...)}: a campaign is drafted and
 * edited long before it launches, so the generated create and replace
 * endpoints do not enforce the launch rules. Whatever launches the campaign
 * validates it against this group itself.
 * </p>
 *
 * {@snippet :
 *
 * public record Launch(@NotBlank(groups = LaunchChecks.class) String landingPage) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    DraftChecks
 * @since  0.9.0
 */
public interface LaunchChecks {
    // Marker interface: a Bean Validation group carries no members.
}
