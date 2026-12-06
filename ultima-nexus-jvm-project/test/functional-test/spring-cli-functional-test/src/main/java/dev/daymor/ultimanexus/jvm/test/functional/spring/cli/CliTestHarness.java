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

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliCommandRegistrar;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.UltimaNexusCli;

/**
 * The template hooks a command-line-driven functional test supplies, and the
 * shared mechanics the CLI suites drive through them.
 *
 * <p>
 * A {@code @ExposeCli} entity publishes no HTTP controller, so its functional
 * test cannot speak to a {@code RestTestClient}. It assembles the same command
 * tree the framework's startup runner builds — every generated {@code @Command}
 * group bean under the root {@link UltimaNexusCli}, resolved through the
 * framework's picocli factory — executes it in-process, and asserts the write
 * against the real table. This interface is the command-line peer of the HTTP
 * {@code FTTestBase}: the generator implements its accessors, and the write suite
 * extends it for its {@code @Test} methods.
 * </p>
 *
 * {@snippet :
 * class CourierCliFT implements FTCliWriteTest {
 *
 *     @Autowired
 *     private CommandLine.IFactory commandFactory;
 *
 *     @Autowired
 *     private ApplicationContext applicationContext;
 *
 *     @Autowired
 *     private DataSource dataSource;
 *
 *     @Override
 *     public CommandLine.IFactory getCommandFactory() {
 *
 *         return commandFactory;
 *     }
 *
 *     @Override
 *     public ApplicationContext getApplicationContext() {
 *
 *         return applicationContext;
 *     }
 *
 *     @Override
 *     public DataSource getDataSource() {
 *
 *         return dataSource;
 *     }
 *
 *     @Override
 *     public String getCommandName() {
 *
 *         return "courier";
 *     }
 *
 *     @Override
 *     public String getTableName() {
 *
 *         return "courier";
 *     }
 *
 *     @Override
 *     public String getSaveBody() {
 *
 *         return "{\"reference\":\"C-1\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface CliTestHarness {

    /** The head of every row-count query the suites assert with. */
    String COUNT_FROM = "SELECT count(*) FROM ";

    /**
     * Returns the picocli factory that resolves generated command beans through
     * the application context.
     *
     * @return the framework's picocli factory
     */
    CommandLine.IFactory getCommandFactory();

    /**
     * Returns the context the generated command-group beans are collected from.
     *
     * @return the application context
     */
    ApplicationContext getApplicationContext();

    /**
     * Returns the data source the persisted write is asserted against.
     *
     * @return the application data source
     */
    DataSource getDataSource();

    /**
     * Returns the generated command-group name (for example {@code "courier"}).
     *
     * @return the entity's command-group name
     */
    String getCommandName();

    /**
     * Returns the snake-case table the entity persists to, asserted against
     * directly because the command line returns no response body.
     *
     * @return the entity's table name
     */
    String getTableName();

    /**
     * Returns a valid JSON body for the {@code save} subcommand — the same body a
     * REST {@code POST} would carry.
     *
     * @return a valid save body
     */
    String getSaveBody();

    /**
     * Returns the tenant every command of the suite runs as, passed to the
     * subcommand's {@code --tenant} option, or {@code null} when the entity
     * belongs to no tenant. A {@code @TenantScoped} entity's store refuses, or
     * confines to no tenant, a write that names none, so its generated suite
     * returns the tenant it binds.
     *
     * @return the suite's tenant, or {@code null} for none
     */
    default @Nullable String getTenant() {

        return null;
    }

    /**
     * Returns the column the entity's rows record their tenant in, or
     * {@code null} when the rows carry none (no tenant scope, or a tenant held
     * by schema rather than by column).
     *
     * @return the tenant column, or {@code null} for none
     */
    default @Nullable String getTenantColumn() {

        return null;
    }

    /**
     * Empties the entity's table before each test so one invocation's rows do not
     * leak into the next assertion. A command-line entity has no HTTP surface to
     * clean through, so the table is truncated directly.
     */
    @BeforeEach
    default void clearTable() {

        jdbc().execute("TRUNCATE TABLE " + getTableName() + " CASCADE");
    }

    /**
     * Assembles the framework's command tree and executes the given arguments
     * in-process, returning the picocli exit code.
     *
     * @param  args the command-line arguments, starting with the command group
     * @return      the exit code the invocation returned
     */
    default int execute(final String... args) {

        return commandLine().execute(args);
    }

    /**
     * Assembles the framework's command tree and executes the given arguments in-process, capturing what the
     * invocation printed.
     *
     * @param  args the command-line arguments, starting with the command group
     * @return      the exit code and the output and error streams of the invocation
     */
    default CliRun run(final String... args) {

        final StringWriter out = new StringWriter();
        final StringWriter err = new StringWriter();
        final CommandLine commandLine = commandLine();

        commandLine.setOut(new PrintWriter(out, true));
        commandLine.setErr(new PrintWriter(err, true));
        final int exitCode = commandLine.execute(args);

        return new CliRun(exitCode, out.toString(), err.toString());
    }

    /**
     * Assembles the command tree the startup runner builds: every generated command group under the root command.
     *
     * @return the assembled command line
     */
    default CommandLine commandLine() {

        final List<Object> commandGroups = getApplicationContext().getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();

        return new CliCommandRegistrar(getCommandFactory(), commandGroups).build();
    }

    /**
     * Counts every row in the entity's table.
     *
     * @return the current row count
     */
    default long rowCount() {

        final Long count = jdbc().queryForObject(COUNT_FROM + getTableName(), Long.class);

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Counts the rows of the entity's table recorded under {@code tenant} in
     * {@code tenantColumn}.
     *
     * @param  tenantColumn the column holding the tenant
     * @param  tenant       the tenant to count
     * @return              the number of the tenant's rows
     */
    default long rowCountOfTenant(final String tenantColumn, final String tenant) {

        final Long count = jdbc().queryForObject(COUNT_FROM + getTableName() + " WHERE " + tenantColumn + " = ?",
            Long.class, tenant);

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Returns a {@link JdbcTemplate} over the application data source.
     *
     * @return a template for the assertion queries
     */
    default JdbcTemplate jdbc() {

        return new JdbcTemplate(getDataSource());
    }
}
