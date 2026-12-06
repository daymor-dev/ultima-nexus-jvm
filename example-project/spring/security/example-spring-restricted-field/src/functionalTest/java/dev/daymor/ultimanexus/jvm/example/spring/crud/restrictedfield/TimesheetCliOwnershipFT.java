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

import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @OwnedBy} holds on the command line: the operator the commands act as owns what it files and reaches
 * only the timesheets it owns.
 *
 * <p>
 * A command carries no signed-in user, so the owner comes from the configured CLI principal. Each case pairs the
 * operator's own row, which the command reaches, with another subject's row, which it does not: a refusal alone would
 * also pass if no command could reach anything.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class TimesheetCliOwnershipFT {

    /** The subcommand filing a timesheet. */
    private static final String SAVE = "save";

    /** The subcommand replacing a timesheet. */
    private static final String UPDATE = "update";

    /** The subcommand removing a timesheet. */
    private static final String DELETE = "delete";

    /** The option carrying the JSON body. */
    private static final String BODY_OPTION = "--body";

    /** Resolves the generated commands through the context. */
    @Autowired
    private CommandLine.IFactory commandFactory;

    /** The context the generated command groups are collected from. */
    @Autowired
    private ApplicationContext applicationContext;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearTimesheets() {

        TimesheetWrites.clear(dataSource);
    }

    @Test
    void shouldFileOwnerLessTimesheetAsTheOperatorsOwn() {

        final int exitCode = run(SAVE, BODY_OPTION, TimesheetWrites.body(TimesheetWrites.WEEK, null));

        assertThat(exitCode).isEqualTo(TimesheetWrites.SUCCESS);
        assertThat(TimesheetWrites.owners(dataSource)).containsExactly(TimesheetWrites.OPERATOR);
    }

    @Test
    void shouldRefuseFilingTimesheetOwnedBySomebodyElse() {

        final int own = run(SAVE, BODY_OPTION, TimesheetWrites.body(TimesheetWrites.WEEK, TimesheetWrites.OPERATOR));
        final int foreign
            = run(SAVE, BODY_OPTION, TimesheetWrites.body(TimesheetWrites.WEEK, TimesheetWrites.SOMEBODY_ELSE));

        assertThat(own).isEqualTo(TimesheetWrites.SUCCESS);
        assertThat(foreign).isNotEqualTo(TimesheetWrites.SUCCESS);
        assertThat(TimesheetWrites.owners(dataSource)).containsExactly(TimesheetWrites.OPERATOR);
    }

    @Test
    void shouldUpdateOnlyTheOperatorsOwnTimesheet() {

        final UUID mine = TimesheetWrites.seed(dataSource, TimesheetWrites.OPERATOR);
        final UUID theirs = TimesheetWrites.seed(dataSource, TimesheetWrites.SOMEBODY_ELSE);

        assertThat(
            run(UPDATE, mine.toString(), BODY_OPTION, TimesheetWrites.bodyOf(mine, TimesheetWrites.UPDATED_WEEK)))
            .isEqualTo(TimesheetWrites.SUCCESS);
        assertThat(
            run(UPDATE, theirs.toString(), BODY_OPTION, TimesheetWrites.bodyOf(theirs, TimesheetWrites.UPDATED_WEEK)))
            .isNotEqualTo(TimesheetWrites.SUCCESS);
        assertThat(TimesheetWrites.weekOf(dataSource, mine)).isEqualTo(TimesheetWrites.UPDATED_WEEK);
        assertThat(TimesheetWrites.weekOf(dataSource, theirs)).isEqualTo(TimesheetWrites.WEEK);
    }

    @Test
    void shouldDeleteOnlyTheOperatorsOwnTimesheet() {

        final UUID mine = TimesheetWrites.seed(dataSource, TimesheetWrites.OPERATOR);
        final UUID theirs = TimesheetWrites.seed(dataSource, TimesheetWrites.SOMEBODY_ELSE);

        assertThat(run(DELETE, mine.toString())).isEqualTo(TimesheetWrites.SUCCESS);
        assertThat(run(DELETE, theirs.toString())).isNotEqualTo(TimesheetWrites.SUCCESS);
        assertThat(TimesheetWrites.weekOf(dataSource, mine)).isNull();
        assertThat(TimesheetWrites.weekOf(dataSource, theirs)).isEqualTo(TimesheetWrites.WEEK);
    }

    private int run(final String... arguments) {

        return TimesheetWrites.runCommand(commandFactory, applicationContext, arguments);
    }
}
