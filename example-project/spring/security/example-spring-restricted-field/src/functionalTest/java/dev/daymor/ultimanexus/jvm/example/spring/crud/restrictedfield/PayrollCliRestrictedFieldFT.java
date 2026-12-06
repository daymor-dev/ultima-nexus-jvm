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
 * Proves the command line writes the restricted {@code salary} as its configured
 * operator, who holds {@code PAYROLL}, and reports a create without it as
 * missing — writing nothing.
 *
 * <p>
 * The refusal half, the same body from an operator without the role, is
 * {@link PayrollCliWithoutRoleFT}: the principal is fixed for a whole
 * application context, so each half needs its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class PayrollCliRestrictedFieldFT {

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
    void shouldCreatePayrollWithTheSalaryWhenTheOperatorHoldsPayroll() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITH_SALARY);

        assertThat(exitCode).isEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).singleElement()
            .satisfies(salary -> assertThat(salary).isEqualByComparingTo(PayrollWrites.SALARY));
    }

    @Test
    void shouldRefuseCreateWithoutTheSalaryAndWriteNothing() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITHOUT_SALARY);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    // The operator holds PAYROLL and not ADMIN, so it reads the tax id masked: saving that read-model
    // back would store the mask, which is refused.
    @Test
    void shouldRefuseTheMaskedTaxIdTheOperatorReadsAndWriteNothing() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITH_MASKED_TAX_ID);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.rows(dataSource)).isZero();
    }
}
