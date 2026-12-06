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
 * Functional test interface for the {@code save} subcommand of an
 * {@code @ExposeCli} entity — a command-line invocation drives a write with no
 * HTTP request.
 *
 * <p>
 * The generator emits a {@code {Entity}Cli} command group whose {@code save}
 * subcommand rebuilds the model from a {@code --body} JSON argument and calls the
 * same write input port a controller or a broker would. This suite executes
 * {@code {command} save --body {...}} through the assembled command tree and
 * asserts the exit code is zero and the row landed in the real database, because
 * the command line returns no response body. When the suite runs as a tenant
 * ({@link #getTenant()}), the invocation names it with {@code --tenant}, and the
 * row must be recorded under that tenant.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest
 * @Import(PostgresContainerTestConfig.class)
 * class CourierCliFT implements FTCliWriteTest {
 *
 *     @Override
 *     public String getCommandName() {
 *
 *         return "courier";
 *     }
 *
 *     // ... other template methods inherited from CliTestHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CliTestHarness
 * @since  0.9.0
 */
public interface FTCliWriteTest extends CliTestHarness {

    /** The generated save subcommand name. */
    String SAVE_SUBCOMMAND = "save";

    /** The option the save subcommand reads the JSON model from. */
    String BODY_OPTION = "--body";

    /** The option a subcommand reads the tenant to run as from. */
    String TENANT_OPTION = "--tenant";

    /** The exit code a successful invocation returns. */
    int SUCCESS_EXIT_CODE = 0;

    /**
     * Asserts a {@code save} invocation exits zero and persists exactly one row.
     */
    @Test
    @DisplayName("A save command-line invocation persists the entity")
    default void shouldPersistEntityWhenSaveCommandExecuted() {

        final List<String> arguments
            = new ArrayList<>(List.of(getCommandName(), SAVE_SUBCOMMAND, BODY_OPTION, getSaveBody()));
        final String tenant = getTenant();

        if (tenant != null) {

            arguments.add(TENANT_OPTION);
            arguments.add(tenant);
        }

        final int exitCode = execute(arguments.toArray(String[]::new));

        Assertions.assertTrue(exitCode == SUCCESS_EXIT_CODE && rowCount() == 1L && storedUnderTenant(tenant),
            () -> "the save command should exit "
                + SUCCESS_EXIT_CODE
                + " and persist one row under tenant "
                + tenant
                + ", but exited "
                + exitCode
                + " with "
                + rowCount()
                + " rows");
    }

    private boolean storedUnderTenant(final @Nullable String tenant) {

        final String tenantColumn = getTenantColumn();

        return tenant == null || tenantColumn == null || rowCountOfTenant(tenantColumn, tenant) == 1L;
    }
}
