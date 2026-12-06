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
 * Proves the command line refuses the restricted {@code salary} from an
 * operator who holds no role, writing nothing — the same body
 * {@link PayrollCliRestrictedFieldFT} saves as an operator holding
 * {@code PAYROLL}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.cli.principal.roles=")
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class PayrollCliWithoutRoleFT {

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
    void clearPayrolls() {

        PayrollWrites.clear(dataSource);
    }

    @Test
    void shouldRefuseTheSalaryAndWriteNothingWhenTheOperatorHoldsNoRole() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITH_SALARY);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    // Without the role the salary can be neither supplied nor left out, so this operator can
    // create no payroll at all -- the documented consequence of a required restricted field.
    @Test
    void shouldRefuseCreateWithoutTheSalaryAsWell() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITHOUT_SALARY);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }
}
