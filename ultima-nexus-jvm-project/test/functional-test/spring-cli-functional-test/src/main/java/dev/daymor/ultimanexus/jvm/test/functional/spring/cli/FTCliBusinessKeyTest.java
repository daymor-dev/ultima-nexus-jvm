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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cli;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Functional test interface for the {@code find-by-business-key} subcommand of an {@code @ExposeCli} entity that
 * declares {@code @BusinessKey}.
 *
 * <p>
 * The suite saves a row through the command line, reads it back by the key the save body carries and asserts the exit
 * code and what the command printed, then reads a key no row holds and asserts the not-found exit code, an empty output
 * stream and the one non-revealing line on the error stream. When the suite runs as a tenant
 * ({@link #getTenant()}), every invocation names it with {@code --tenant}, so the read is confined to the tenant the
 * row was written under.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest
 * @Import(PostgresContainerTestConfig.class)
 * class CourierCliFT implements FTCliWriteTest, FTCliBusinessKeyTest {
 *
 *     @Override
 *     public String[] getBusinessKeyArguments() {
 *
 *         return new String[] {
 *             "SampleReference"
 *         };
 *     }
 *
 *     // ... other template methods inherited from CliTestHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CliTestHarness
 * @see    FTCliWriteTest
 * @since  0.9.0
 */
public interface FTCliBusinessKeyTest extends CliTestHarness {

    /** The generated lookup subcommand name. */
    String LOOKUP_SUBCOMMAND = "find-by-business-key";

    /** The generated save subcommand name. */
    String SAVE_SUBCOMMAND = "save";

    /** The option the save subcommand reads the JSON model from. */
    String BODY_OPTION = "--body";

    /** The option a subcommand reads the tenant to run as from. */
    String TENANT_OPTION = "--tenant";

    /** How many lines a lookup prints when it found its row, and reports when it did not. */
    long ONE_LINE = 1L;

    /** The exit code a lookup that printed its row returns. */
    int FOUND_EXIT_CODE = 0;

    /** The exit code a lookup that found no visible row returns. */
    int NOT_FOUND_EXIT_CODE = 4;

    /**
     * Returns the key values, one per key property in key order, the {@link #getSaveBody() save body} persists.
     *
     * @return the arguments naming the saved row
     */
    String[] getBusinessKeyArguments();

    /**
     * Returns key values, one per key property in key order, no saved row holds.
     *
     * @return the arguments naming no row
     */
    String[] getAbsentBusinessKeyArguments();

    /**
     * Asserts a saved row is printed, as one line carrying its key, when read by its key.
     */
    @Test
    @DisplayName("A find-by-business-key invocation prints the saved row")
    default void shouldPrintTheSavedRowWhenReadByItsBusinessKey() {

        final int saved = execute(withTenant(List.of(getCommandName(), SAVE_SUBCOMMAND, BODY_OPTION, getSaveBody())));
        final CliRun run = run(withTenant(lookup(getBusinessKeyArguments())));

        Assertions.assertTrue(saved == FOUND_EXIT_CODE && run.exitCode() == FOUND_EXIT_CODE && printsEveryKey(run),
            () -> "the lookup should exit "
                + FOUND_EXIT_CODE
                + " and print one line carrying every key value after a save that exited "
                + saved
                + ", but "
                + describe(run));
    }

    /**
     * Asserts a key no row holds exits with the not-found code, prints no row and reports one line.
     */
    @Test
    @DisplayName("A find-by-business-key invocation of an absent key exits with the not-found code")
    default void shouldExitWithNotFoundWhenNoRowHoldsTheBusinessKey() {

        final CliRun run = run(withTenant(lookup(getAbsentBusinessKeyArguments())));

        Assertions.assertTrue(
            run.exitCode() == NOT_FOUND_EXIT_CODE
                && run.out().isEmpty()
                && run.err().strip().lines().count() == ONE_LINE,
            () -> "the lookup of an absent key should exit "
                + NOT_FOUND_EXIT_CODE
                + " printing nothing and reporting one line, but "
                + describe(run));
    }

    private String describe(final CliRun run) {

        return "it exited " + run.exitCode() + " printing '" + run.out() + "' and reporting '" + run.err() + "'";
    }

    private boolean printsEveryKey(final CliRun run) {

        if (run.out().strip().lines().count() != ONE_LINE) {

            return false;
        }

        for (final String value: getBusinessKeyArguments()) {

            if (!run.out().contains(value)) {

                return false;
            }
        }
        return true;
    }

    private List<String> lookup(final String... keyArguments) {

        final List<String> arguments = new ArrayList<>(List.of(getCommandName(), LOOKUP_SUBCOMMAND));
        arguments.addAll(List.of(keyArguments));
        return arguments;
    }

    private String[] withTenant(final List<String> arguments) {

        final List<String> named = new ArrayList<>(arguments);
        final @Nullable String tenant = getTenant();

        if (tenant != null) {

            named.add(TENANT_OPTION);
            named.add(tenant);
        }
        return named.toArray(String[]::new);
    }
}
