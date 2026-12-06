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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * A change to one text column of a reactive message-driven entity's save payload, which the reactive patch and bulk
 * update suites send and then look for in the persisted row.
 *
 * <p>
 * A reactive function swallows a refused message instead of failing the sender, so a suite cannot tell a refused
 * command from one that changed nothing observable; it proves the command by an effect no other command produces. The
 * mutation anchors on the entity's first writable plain {@code String} column (the one the REST patch suite anchors
 * on) and appends a marker to the value the save payload already carries for it, so the mutated payload is as valid
 * as the save payload and the marked value appears in the row only once the command has run.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ReactiveMessagingMutation> mutation = ReactiveMessagingMutation.of(metadata);
 *
 * String patchBody = mutation.orElseThrow().mutatedPayload();
 *
 * String marker = mutation.orElseThrow().mutatedValue();
 * }
 *
 * @param  mutatedPayload the save payload with the anchor column's value replaced by the mutated one
 * @param  mutatedValue   the value the anchor column carries after the mutation
 * @param  patchBody      a body naming only the anchor column with its mutated value, as a patch carries it
 * @author                Malcolm Rozé
 * @see                   ReactiveMessagingSuiteGates
 * @since                 0.9.0
 */
record ReactiveMessagingMutation(String mutatedPayload, String mutatedValue, String patchBody) {

    /** The text appended to the saved value to mark it as mutated. */
    private static final String MARKER = " patched";

    /**
     * Resolves the mutation of the entity's save payload.
     *
     * @param  metadata the entity metadata
     * @return          the mutation, or empty when the entity has no writable plain {@code String} column or the save
     *                  payload carries no value for it
     */
    static Optional<ReactiveMessagingMutation> of(final EntityMetadata metadata) {

        final String field = EmitterFields.firstMutableStringField(metadata);

        if (field == null) {

            return Optional.empty();
        }
        final String savePayload = CommandPrincipalSuite.saveBody(metadata);
        final Matcher member = Pattern.compile('"' + Pattern.quote(field) + "\":\"([^\"\\\\]*)\"").matcher(savePayload);

        if (!member.find()) {

            return Optional.empty();
        }
        final String value = member.group(1) + MARKER;
        final String payload = savePayload.substring(0, member.start(1)) + value + savePayload.substring(member.end(1));
        return Optional.of(new ReactiveMessagingMutation(payload, value, "{\"" + field + "\":\"" + value + "\"}"));
    }
}
