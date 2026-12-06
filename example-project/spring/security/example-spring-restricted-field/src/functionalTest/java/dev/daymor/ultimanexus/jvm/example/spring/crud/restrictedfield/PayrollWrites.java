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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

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
 * The writes the restricted-field functional tests issue over the command line
 * and the test broker, and the table they read the outcome from.
 *
 * <p>
 * The outcome is read from the table rather than from the surface: a command
 * line answers with an exit code and a message with nothing at all, so the rows
 * are the only proof of what was written.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PayrollWrites {

    /** A create carrying the restricted salary. */
    static final String WITH_SALARY = "{\"employeeName\":\"Jane\",\"taxId\":\"123456789\",\"salary\":50000}";

    /** A create leaving the restricted salary out. */
    static final String WITHOUT_SALARY = "{\"employeeName\":\"Jane\",\"taxId\":\"123456789\"}";

    /** A create carrying the salary its operator may write and the mask an operator without ADMIN reads of a tax id. */
    static final String WITH_MASKED_TAX_ID = "{\"employeeName\":\"Jane\",\"taxId\":\"***6789\",\"salary\":50000}";

    /** A create carrying the salary its operator may write, but no employee name. */
    static final String WITHOUT_NAME = "{\"taxId\":\"123456789\",\"salary\":50000}";

    /** A create carrying every field its operator may write, but a blank employee name. */
    static final String WITH_BLANK_NAME = "{\"employeeName\":\" \",\"taxId\":\"123456789\",\"salary\":50000}";

    /** The salary {@link #WITH_SALARY} carries. */
    static final BigDecimal SALARY = new BigDecimal("50000");

    /** The exit code a successful command returns. */
    static final int SUCCESS = 0;

    /** The generated save consumer's binding, which the test binder also uses as its destination. */
    static final String SAVE_DESTINATION = "payrollSave-in-0";

    /** The generated bulk save consumer's binding, which the test binder also uses as its destination. */
    static final String SAVE_ALL_DESTINATION = "payrollSaveAll-in-0";

    /** The entity type a payroll command names. */
    private static final String ENTITY_TYPE = "Payroll";

    /** The table the payrolls are stored in, which the command group is also named after. */
    private static final String TABLE = "payroll";

    private PayrollWrites() {

        // Not instantiable
    }

    /**
     * Runs a payroll save on the command line, as the application's runner would.
     *
     * @param  factory the picocli factory resolving the generated commands.
     * @param  context the context the generated command groups are collected from.
     * @param  body    the JSON body.
     * @return         the command's exit code.
     */
    static
        int saveOnCommandLine(final CommandLine.IFactory factory, final ApplicationContext context, final String body) {

        final List<Object> commandGroups = context.getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();
        return new CliCommandRegistrar(factory, commandGroups).build().execute(TABLE, "save", "--body", body);
    }

    /**
     * Sends a payroll save command through the test broker.
     *
     * @param input the test binder's input.
     * @param body  the serialized payroll.
     */
    static void saveOverBroker(final InputDestination input, final String body) {

        input.send(MessageBuilder.withPayload(saveCommand(body)).build(), SAVE_DESTINATION);
    }

    /**
     * Returns the payroll save command a broker delivers.
     *
     * @param  body the serialized payroll.
     * @return      the save command.
     */
    static EventMessage saveCommand(final String body) {

        return new EventMessage(EventType.CREATED, ENTITY_TYPE, "", body, Instant.now());
    }

    /**
     * Sends one bulk payroll save command, carrying every body as an item,
     * through the test broker.
     *
     * @param input  the test binder's input.
     * @param bodies the serialized payrolls, in batch order.
     */
    static void saveAllOverBroker(final InputDestination input, final String... bodies) {

        final String items = "[" + String.join(",", bodies) + "]";
        final EventMessage message = new EventMessage(EventType.CREATED, ENTITY_TYPE, "", items, Instant.now());
        input.send(MessageBuilder.withPayload(message).build(), SAVE_ALL_DESTINATION);
    }

    /**
     * Empties the payroll table, so one case's rows never answer another's.
     *
     * @param dataSource the application's data source.
     */
    static void clear(final DataSource dataSource) {

        new JdbcTemplate(dataSource).execute("TRUNCATE TABLE " + TABLE + " CASCADE");
    }

    /**
     * Returns the number of payroll rows stored.
     *
     * @param  dataSource the application's data source.
     * @return            the row count.
     */
    static int rows(final DataSource dataSource) {

        return new JdbcTemplate(dataSource).queryForObject("SELECT count(*) FROM " + TABLE, Integer.class);
    }

    /**
     * Returns the salaries stored, one per payroll row.
     *
     * @param  dataSource the application's data source.
     * @return            the stored salaries.
     */
    static List<BigDecimal> salaries(final DataSource dataSource) {

        return new JdbcTemplate(dataSource).queryForList("SELECT salary FROM " + TABLE, BigDecimal.class);
    }
}
