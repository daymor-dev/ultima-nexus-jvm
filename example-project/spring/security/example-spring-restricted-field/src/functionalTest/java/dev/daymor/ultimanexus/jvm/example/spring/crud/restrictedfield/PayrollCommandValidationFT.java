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
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.MessageCommandDispatcher;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves a broker message and a command-line command are validated against
 * the constraints a REST body is: a create leaving out the required employee
 * name is refused with the field named, before anything is written, even
 * though its operator may write every field it does carry.
 *
 * <p>
 * The messaging half calls the generated dispatcher bean directly, so the
 * refusal's message is observed rather than inferred: whether a broker
 * rethrows a failed command or routes it to an error channel is the binder's
 * policy.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=payrollSave")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@ActiveProfiles("test")
class PayrollCommandValidationFT {

    /** The field every refusal must name. */
    private static final String EMPLOYEE_NAME = "employeeName";

    /** The generated messaging dispatcher bean. */
    private static final String DISPATCHER_BEAN = "payrollCommandDispatcher";

    /** Resolves the generated commands through the context. */
    @Autowired
    private CommandLine.IFactory commandFactory;

    /** The context the generated beans are read from. */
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
    void shouldRefuseMessageCreateMissingRequiredFieldNamingIt() {

        final MessageCommandDispatcher<?, ?> dispatcher
            = applicationContext.getBean(DISPATCHER_BEAN, MessageCommandDispatcher.class);

        assertThatThrownBy(() -> dispatcher.onSave(PayrollWrites.saveCommand(PayrollWrites.WITHOUT_NAME)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(EMPLOYEE_NAME);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    @Test
    void shouldRefuseCommandLineCreateMissingRequiredFieldAndWriteNothing() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITHOUT_NAME);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    @Test
    void shouldRefuseMessageCreateWithBlankNameNamingTheField() {

        final MessageCommandDispatcher<?, ?> dispatcher
            = applicationContext.getBean(DISPATCHER_BEAN, MessageCommandDispatcher.class);

        assertThatThrownBy(() -> dispatcher.onSave(PayrollWrites.saveCommand(PayrollWrites.WITH_BLANK_NAME)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(EMPLOYEE_NAME);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    @Test
    void shouldRefuseCommandLineCreateWithBlankNameAndWriteNothing() {

        final int exitCode
            = PayrollWrites.saveOnCommandLine(commandFactory, applicationContext, PayrollWrites.WITH_BLANK_NAME);

        assertThat(exitCode).isNotEqualTo(PayrollWrites.SUCCESS);
        assertThat(PayrollWrites.salaries(dataSource)).isEmpty();
    }

    @Test
    void shouldStillAcceptValidMessageCreate() {

        final MessageCommandDispatcher<?, ?> dispatcher
            = applicationContext.getBean(DISPATCHER_BEAN, MessageCommandDispatcher.class);

        dispatcher.onSave(PayrollWrites.saveCommand(PayrollWrites.WITH_SALARY));

        assertThat(PayrollWrites.salaries(dataSource)).singleElement()
            .satisfies(salary -> assertThat(salary).isEqualByComparingTo(PayrollWrites.SALARY));
    }
}
