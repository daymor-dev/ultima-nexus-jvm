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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.support.MessageBuilder;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliCommandRegistrar;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.UltimaNexusCli;

/**
 * The writes the ownership functional tests issue over the command line and the test broker, and the table they read
 * the outcome from.
 *
 * <p>
 * The outcome is read from the table rather than from the surface: a command line answers with an exit code and a
 * message with nothing at all, so the rows are the only proof of what was written. Another subject's rows are seeded
 * straight into the table, because neither surface can read a row back and no principal of these tests is that
 * subject.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TimesheetWrites {

    /** The subject the command line acts as, as configured in {@code application.properties}. */
    static final String OPERATOR = "payroll-operator";

    /** The subject the broker consumers act as, as configured in {@code application.properties}. */
    static final String IMPORTER = "payroll-importer";

    /** A subject neither surface acts as. */
    static final String SOMEBODY_ELSE = "somebody-else";

    /** The exit code a successful command returns. */
    static final int SUCCESS = 0;

    /** The week a seeded timesheet covers. */
    static final String WEEK = "2026-W40";

    /** The week an update writes. */
    static final String UPDATED_WEEK = "2026-W41";

    /** The entity type a timesheet command names. */
    private static final String ENTITY_TYPE = "Timesheet";

    /** The table the timesheets are stored in, which the command group is also named after. */
    private static final String TABLE = "timesheet";

    private TimesheetWrites() {

        // Not instantiable
    }

    /**
     * Runs a timesheet command, as the application's runner would.
     *
     * @param  factory   the picocli factory resolving the generated commands.
     * @param  context   the context the generated command groups are collected from.
     * @param  arguments the subcommand and its arguments.
     * @return           the command's exit code.
     */
    static int runCommand(
        final CommandLine.IFactory factory, final ApplicationContext context, final String... arguments) {

        final List<Object> commandGroups = context.getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();
        final String[] command = new String[arguments.length + 1];

        command[0] = TABLE;
        System.arraycopy(arguments, 0, command, 1, arguments.length);
        return new CliCommandRegistrar(factory, commandGroups).build().execute(command);
    }

    /**
     * Returns the JSON body of an update to an existing timesheet, which must name the timesheet it replaces.
     *
     * @param  id   the identifier of the timesheet being replaced.
     * @param  week the week it covers.
     * @return      the body, leaving the owner out.
     */
    static String bodyOf(final UUID id, final String week) {

        return "{\"id\":\"" + id + "\"," + weekMember(week) + "}";
    }

    /**
     * Returns the JSON body of a timesheet.
     *
     * @param  week  the week it covers.
     * @param  owner the owner it names, or {@code null} to leave the owner out.
     * @return       the body.
     */
    static String body(final String week, final String owner) {

        if (owner == null) {

            return "{" + weekMember(week) + "}";
        }
        return "{" + weekMember(week) + ",\"owner\":\"" + owner + "\"}";
    }

    private static String weekMember(final String week) {

        return "\"week\":\"" + week + "\"";
    }

    /**
     * Sends a timesheet command through the test broker.
     *
     * @param input       the test binder's input.
     * @param type        the lifecycle change the message carries.
     * @param id          the target timesheet's identifier, or an empty text for a create.
     * @param body        the serialized timesheet, or an empty text for a delete.
     * @param destination the consumer's binding.
     */
    static void send(
        final InputDestination input, final EventType type, final String id, final String body,
        final String destination) {

        input.send(MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now())).build(),
            destination);
    }

    /**
     * Empties the timesheet table, so one case's rows never answer another's.
     *
     * @param dataSource the application's data source.
     */
    static void clear(final DataSource dataSource) {

        new JdbcTemplate(dataSource).execute("TRUNCATE TABLE " + TABLE + " CASCADE");
    }

    /**
     * Stores a timesheet owned by the given subject straight into the table.
     *
     * @param  dataSource the application's data source.
     * @param  owner      the owning subject.
     * @return            the stored timesheet's identifier.
     */
    static UUID seed(final DataSource dataSource, final String owner) {

        final UUID id = UUID.randomUUID();

        new JdbcTemplate(dataSource).update("INSERT INTO " + TABLE + " (id, week, owner) VALUES (?, ?, ?)", id, WEEK,
            owner);
        return id;
    }

    /**
     * Returns the owners stored, one per timesheet row.
     *
     * @param  dataSource the application's data source.
     * @return            the stored owners.
     */
    static List<String> owners(final DataSource dataSource) {

        return new JdbcTemplate(dataSource).queryForList("SELECT owner FROM " + TABLE, String.class);
    }

    /**
     * Returns the week a stored timesheet covers.
     *
     * @param  dataSource the application's data source.
     * @param  id         the timesheet's identifier.
     * @return            the stored week, or {@code null} when no such row exists.
     */
    static String weekOf(final DataSource dataSource, final UUID id) {

        return new JdbcTemplate(dataSource)
            .queryForList("SELECT week FROM " + TABLE + " WHERE id = ?", String.class, id)
            .stream()
            .findFirst()
            .orElse(null);
    }
}
