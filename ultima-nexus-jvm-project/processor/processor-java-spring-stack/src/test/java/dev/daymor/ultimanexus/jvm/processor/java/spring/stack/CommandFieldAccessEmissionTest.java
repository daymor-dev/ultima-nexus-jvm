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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.cli.SpringCliClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the restricted-field check the command-line and messaging
 * generators emit: which binding receives the surface's principal, and the
 * rules and field reader the check is built from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CommandFieldAccessEmissionTest {

    /** The acting-roles expression the emitted check is handed. */
    private static final CodeBlock ROLES = CodeBlock.of("roles");

    /** The generated blocking dispatcher bean's name. */
    private static final String DISPATCHER_BEAN = "payrollCommandDispatcher";

    /** The principal parameter every binding receives. */
    private static final String PRINCIPAL = "principal";

    /** The binder parameter every binding receives to act as its principal. */
    private static final String PRINCIPAL_BINDER = "principalBinder";

    /** The binder type the principal binder provider carries. */
    private static final ClassName INBOUND_PRINCIPAL_BINDER = SpringEventClassNames.INBOUND_PRINCIPAL_BINDER;

    /** The call wrapping the tenant binder so the command acts as the principal. */
    private static final String ACTING_AS = ".actingAs(principalBinder.getIfAvailable(";

    /**
     * The restricted salary rule as the generated check spells it. A method body renders
     * its types fully qualified, so the rule is matched from the simple name on.
     */
    private static final String SALARY_RULE = "RestrictedFieldWrite(\"salary\", java.util.Set.of(\"PAYROLL\"), true)";

    /** The constraint check every entity is handed — alone when it restricts nothing. */
    private static final String UNRESTRICTED_ACCESS = "commandValidators.getIfAvailable("
        + "dev.daymor.ultimanexus.jvm.application.contract.writable.CommandValidator::none).<";

    /** Where the constraint check names its groups. */
    private static final String CHECKING = ">checking(";

    /** Describes which variant of the entity an assertion is about. */
    private static final String RESTRICTED_VARIANT = "restricted = %s";

    /** The binding parameter the constraint check reads the application's validator from. */
    private static final String VALIDATORS = "commandValidators";

    /** The groups a create is validated against, for an entity declaring none. */
    private static final String CREATE_GROUPS = "java.util.List.of(jakarta.validation.groups.Default.class, "
        + "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate.class)";

    /** The acting roles read from the command-line principal. */
    private static final String CLI_ROLES = "CliPrincipal::anonymous).roles()";

    /** The acting roles read from the messaging principal. */
    private static final String MESSAGING_ROLES = "MessagingPrincipal::anonymous).roles()";

    @Test
    void shouldHandTheMessagingDispatcherTheConsumerPrincipalWhenTheEntityRestrictsWrite() {

        final MethodSpec bean = method(messagingConfig(true), DISPATCHER_BEAN);

        assertThat(parameter(bean, PRINCIPAL).type).isEqualTo(provider(SpringEventClassNames.MESSAGING_PRINCIPAL));
        assertThat(bean.code.toString()).contains(SALARY_RULE).contains(MESSAGING_ROLES);
    }

    @Test
    void shouldLeaveTheMessagingDispatcherUnrestrictedButActingAsThePrincipalWhenTheEntityRestrictsNothing() {

        final MethodSpec bean = method(messagingConfig(false), DISPATCHER_BEAN);

        assertThat(parameter(bean, PRINCIPAL).type).isEqualTo(provider(SpringEventClassNames.MESSAGING_PRINCIPAL));
        assertThat(parameter(bean, PRINCIPAL_BINDER).type).isEqualTo(provider(INBOUND_PRINCIPAL_BINDER));
        assertThat(bean.code.toString()).contains(ACTING_AS)
            .contains("MessagingPrincipal::anonymous)")
            .doesNotContain(SALARY_RULE);
        assertThat(bean.code.toString()).contains(UNRESTRICTED_ACCESS + modelOf(false).canonicalName() + CHECKING)
            .doesNotContain("CommandFieldAccess");
    }

    @Test
    void shouldValidateEveryCommandAgainstTheRestGroupsWhetherOrNotTheEntityRestrictsWrite() {

        for (final boolean restricted: new boolean[] {
            true, false
        }) {

            final MethodSpec bean = method(messagingConfig(restricted), DISPATCHER_BEAN);

            assertThat(parameter(bean, VALIDATORS).type).as(RESTRICTED_VARIANT, restricted)
                .isEqualTo(provider(ProcessorClassNames.COMMAND_VALIDATOR));
            assertThat(bean.code.toString()).as(RESTRICTED_VARIANT, restricted).contains(CREATE_GROUPS);
        }
    }

    @Test
    void shouldRunTheConstraintCheckAfterTheRestrictedFieldCheck() {

        final String code
            = new CommandFieldAccessEmission(RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), true),
                RestrictedWriteFixtures.ENTITY_TYPE).writeChecks(ROLES).toString();

        assertThat(code).as("the field refusal names the principal's gap before any constraint message")
            .containsSubsequence("new dev.daymor.ultimanexus.jvm.application.contract.security.CommandFieldAccess",
                ".andThen(", CHECKING);
    }

    @Test
    void shouldHandTheReactiveDispatcherTheConsumerPrincipalWhenTheEntityRestrictsWrite() {

        final EntityMetadata metadata
            = RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.reactiveMessaging(), true);
        final TypeSpec config
            = new ReactiveMessageConsumerConfigGenerator(metadata, RestrictedWriteFixtures.PROCESSOR_NAME)
                .generate().typeSpec;
        final MethodSpec bean = method(config, DISPATCHER_BEAN);

        assertThat(parameter(bean, PRINCIPAL).type).isEqualTo(provider(SpringEventClassNames.MESSAGING_PRINCIPAL));
        assertThat(bean.code.toString()).contains(SALARY_RULE).contains(MESSAGING_ROLES);
    }

    @Test
    void shouldHandEveryWritingSubcommandTheOperatorPrincipalWhenTheEntityRestrictsWrite() {

        final TypeSpec cli = cliConfig(true);

        assertThat(cli.typeSpecs).isNotEmpty();

        for (final TypeSpec subcommand: cli.typeSpecs) {

            final MethodSpec constructor = constructorOf(subcommand);
            assertThat(parameter(constructor, PRINCIPAL).type).as(subcommand.name)
                .isEqualTo(provider(SpringCliClassNames.CLI_PRINCIPAL));
            assertThat(constructor.code.toString()).as(subcommand.name).contains(SALARY_RULE).contains(CLI_ROLES);
        }
    }

    @Test
    void shouldLeaveTheSubcommandsUnrestrictedButActingAsThePrincipalWhenTheEntityRestrictsNothing() {

        for (final TypeSpec subcommand: cliConfig(false).typeSpecs) {

            final MethodSpec constructor = constructorOf(subcommand);
            assertThat(parameter(constructor, PRINCIPAL).type).as(subcommand.name)
                .isEqualTo(provider(SpringCliClassNames.CLI_PRINCIPAL));
            assertThat(parameter(constructor, PRINCIPAL_BINDER).type).as(subcommand.name)
                .isEqualTo(provider(INBOUND_PRINCIPAL_BINDER));
            assertThat(constructor.code.toString()).as(subcommand.name)
                .contains(UNRESTRICTED_ACCESS)
                .contains(ACTING_AS)
                .doesNotContain(SALARY_RULE);
        }
    }

    @Test
    void shouldReadOnlyTheWriteRestrictedFieldsThroughTheModelsGetters() {

        final CodeBlock access
            = new CommandFieldAccessEmission(RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), true),
                RestrictedWriteFixtures.ENTITY_TYPE).writeChecks(ROLES);
        final String code = access.toString();

        assertThat(code).contains("case \"salary\" -> model.getSalary();").contains("default -> null;");
        assertThat(code).as("a read-gated field anyone may write is not a restricted write")
            .doesNotContain("RestrictedFieldWrite(\"taxId\"");
    }

    @Test
    void shouldGuardTheMaskOfFieldReadMaskedButWritableByAnyone() {

        final String code
            = new CommandFieldAccessEmission(RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), true),
                RestrictedWriteFixtures.ENTITY_TYPE).writeChecks(ROLES).toString();

        assertThat(code)
            .contains("new dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite(\"taxId\", "
                + "java.util.Set.of(\"ADMIN\"), dev.daymor.ultimanexus.jvm.annotation.MaskStrategy.LAST_FOUR)")
            .contains("case \"taxId\" -> model.getTaxId();");
    }

    @Test
    void shouldReadTheComponentAccessorWhenTheWrittenTypeIsTheSourceRecord() {

        final String code
            = new CommandFieldAccessEmission(RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), true),
                RestrictedWriteFixtures.SOURCE_TYPE).writeChecks(ROLES).toString();

        assertThat(code).contains("case \"salary\" -> model.salary();");
    }

    private static TypeSpec messagingConfig(final boolean restricted) {

        return new MessageConsumerConfigGenerator(
            RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), restricted), BulkConfig.disabled(),
            RestrictedWriteFixtures.PROCESSOR_NAME).generate().typeSpec;
    }

    private static TypeSpec cliConfig(final boolean restricted) {

        return new CliCommandConfigGenerator(
            RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.commandLine(), restricted),
            RestrictedWriteFixtures.PROCESSOR_NAME).generate().typeSpec;
    }

    private static ClassName modelOf(final boolean restricted) {

        return DomainTypes.domainOf(RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), restricted));
    }

    private static TypeName provider(final ClassName principal) {

        return ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, principal);
    }

    private static MethodSpec method(final TypeSpec type, final String name) {

        final List<MethodSpec> matches = type.methodSpecs.stream().filter(method -> method.name.equals(name)).toList();
        assertThat(matches).as(type.name + "." + name).hasSize(1);
        return matches.get(0);
    }

    private static MethodSpec constructorOf(final TypeSpec type) {

        final List<MethodSpec> constructors = type.methodSpecs.stream().filter(MethodSpec::isConstructor).toList();
        assertThat(constructors).as(type.name + " constructor").hasSize(1);
        return constructors.get(0);
    }

    private static ParameterSpec parameter(final MethodSpec method, final String name) {

        final List<ParameterSpec> matches
            = method.parameters.stream().filter(parameter -> parameter.name.equals(name)).toList();
        assertThat(matches).as(method.name + "(" + name + ")").hasSize(1);
        return matches.get(0);
    }
}
