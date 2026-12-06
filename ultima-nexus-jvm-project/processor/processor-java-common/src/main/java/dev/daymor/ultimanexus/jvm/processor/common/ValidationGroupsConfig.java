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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

/**
 * Resolved request-body validation groups of {@code @GenerateDto}, per write
 * operation.
 *
 * <p>
 * {@link #everyWrite()} carries {@code validationGroups} — the groups every
 * write body is validated against. {@link #create()} carries
 * {@code createGroups}, added on a create (single, sub-resource and bulk), and
 * {@link #replace()} carries {@code replaceGroups}, added on a full replacement
 * (single, bulk and filtered). Every list keeps the source order, which is the
 * order the groups are emitted in.
 * </p>
 *
 * {@snippet :
 *
 * ValidationGroupsConfig groups = new ValidationGroupsConfig(List.of("com.acme.DraftChecks"),
 *     List.of("com.acme.OnCreate"), List.of("com.acme.OnReplace"));
 *
 * if (!groups.isEmpty()) {
 *
 *     // re-declare the write handlers with their per-operation groups
 * }
 * }
 *
 * @param  everyWrite the group FQNs every write body is validated against;
 *                    defensively copied
 * @param  create     the group FQNs a create body is additionally validated
 *                    against; defensively copied
 * @param  replace    the group FQNs a replacement body is additionally
 *                    validated against; defensively copied
 * @author            Malcolm Rozé
 * @see               DtoConfig
 * @since             0.9.0
 */
public record ValidationGroupsConfig(List<String> everyWrite, List<String> create, List<String> replace) {

    /** No declared groups: every body is validated against the default group. */
    public static final ValidationGroupsConfig NONE = new ValidationGroupsConfig(List.of(), List.of(), List.of());

    /**
     * Canonical constructor that defensively copies the three group lists.
     *
     * @param everyWrite the groups of every write
     * @param create     the groups added on create
     * @param replace    the groups added on replace
     */
    public ValidationGroupsConfig {

        everyWrite = List.copyOf(everyWrite);
        create = List.copyOf(create);
        replace = List.copyOf(replace);
    }

    /**
     * Returns whether no group is declared for any operation, so every body
     * keeps Jakarta's default-group validation.
     *
     * {@snippet :
     *
     * boolean inherited = ValidationGroupsConfig.NONE.isEmpty(); // true
     * }
     *
     * @return {@code true} when all three lists are empty
     */
    public boolean isEmpty() {

        return everyWrite.isEmpty() && create.isEmpty() && replace.isEmpty();
    }
}
