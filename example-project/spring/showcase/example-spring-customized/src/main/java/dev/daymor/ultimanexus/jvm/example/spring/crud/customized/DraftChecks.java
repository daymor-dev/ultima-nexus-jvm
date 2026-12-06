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
 * Validation group of the rules every saved {@link Campaign} must satisfy,
 * whether it is being created or edited.
 *
 * <p>
 * {@link Campaign} lists this group in
 * {@code @GenerateDto(validationGroups = ...)}, so the generated create and
 * replace endpoints validate their request body against it.
 * </p>
 *
 * {@snippet :
 *
 * public record Budget(@PositiveOrZero(groups = DraftChecks.class) Double amount) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    LaunchChecks
 * @since  0.9.0
 */
public interface DraftChecks {
    // Marker interface: a Bean Validation group carries no members.
}
