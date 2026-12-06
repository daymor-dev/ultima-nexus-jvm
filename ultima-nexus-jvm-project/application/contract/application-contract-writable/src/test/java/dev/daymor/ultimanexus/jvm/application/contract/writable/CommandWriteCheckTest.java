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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CommandWriteCheck}, {@link RequiredOnCreateCheck} and
 * {@link CommandValidator#none()}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CommandWriteCheckTest {

    /** A complete memo. */
    private static final Memo COMPLETE = new Memo("Standup", "ops");

    /** The check requiring both memo fields on create. */
    private static final RequiredOnCreateCheck<Memo> REQUIRED
        = RequiredOnCreateCheck.<Memo>builder().field("title", Memo::title).field("owner", Memo::owner).build();

    @Test
    void shouldNameEveryMissingFieldInOrderWhenCreateLeavesThemOut() {

        assertThatThrownBy(() -> REQUIRED.checkCreate(new Memo(null, null))).isInstanceOf(InvalidInputException.class)
            .hasMessage("Invalid input: owner: must not be null; title: must not be null");
    }

    @Test
    void shouldAcceptCreateCarryingEveryRequiredField() {

        assertThatCode(() -> REQUIRED.checkCreate(COMPLETE)).doesNotThrowAnyException();
    }

    @Test
    void shouldNeverRefuseReplacement() {

        assertThatCode(() -> REQUIRED.checkReplace(new Memo(null, null)))
            .as("a replacement keeps the stored value of what it leaves out")
            .doesNotThrowAnyException();
    }

    @Test
    void shouldNeverRefusePatch() {

        assertThatCode(() -> REQUIRED.checkPatch(new Memo(null, null)))
            .as("a patch keeps the stored value of what it leaves out")
            .doesNotThrowAnyException();
        assertThatCode(() -> CommandWriteCheck.<Memo>none().checkPatch(COMPLETE)).doesNotThrowAnyException();
    }

    @Test
    void shouldRunBothChecksInOrderWhenChained() {

        final List<String> calls = new ArrayList<>();
        final CommandWriteCheck<Memo> chained = recording(calls, "first").andThen(recording(calls, "second"));

        chained.checkCreate(COMPLETE);
        chained.checkReplace(COMPLETE);
        chained.checkPatch(COMPLETE);

        assertThat(calls).containsExactly("first:create", "second:create", "first:replace", "second:replace",
            "first:patch", "second:patch");
    }

    @Test
    void shouldStopAtTheFirstRefusalWhenChained() {

        final List<String> calls = new ArrayList<>();
        final CommandWriteCheck<Memo> chained = REQUIRED.andThen(recording(calls, "after"));

        assertThatThrownBy(() -> chained.checkCreate(new Memo(null, "ops"))).isInstanceOf(InvalidInputException.class);
        assertThat(calls).isEmpty();
    }

    @Test
    void shouldAcceptEveryModelWhenNoValidatorIsConfigured() {

        final CommandWriteCheck<Memo> check = CommandValidator.none().checking(List.of(), List.of());

        assertThatCode(() -> check.checkCreate(new Memo(null, null))).doesNotThrowAnyException();
        assertThatCode(() -> CommandWriteCheck.<Memo>none().checkReplace(COMPLETE)).doesNotThrowAnyException();
    }

    private static CommandWriteCheck<Memo> recording(final List<String> calls, final String name) {

        return new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final Memo model) {

                calls.add(name + ":create");
            }

            @Override
            public void checkReplace(final Memo model) {

                calls.add(name + ":replace");
            }

            @Override
            public void checkPatch(final Memo model) {

                calls.add(name + ":patch");
            }
        };
    }

    /**
     * A model with two fields a create must carry.
     *
     * @param title what the memo is about.
     * @param owner who wrote it.
     */
    private record Memo(@Nullable String title, @Nullable String owner) {}
}
