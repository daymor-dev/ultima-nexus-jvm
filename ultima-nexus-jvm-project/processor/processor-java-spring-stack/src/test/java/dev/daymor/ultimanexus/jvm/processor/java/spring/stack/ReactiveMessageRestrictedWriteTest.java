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

import java.util.EnumSet;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving the write checks {@link ReactiveMessageConsumerConfigGenerator} emits for the reactive patch and
 * bulk dispatchers: a patch gets the checks every write gets (the dispatcher runs them as a patch, which
 * leaves out what judges a whole model), a bulk write has every item checked for the restricted fields and the
 * constraints.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessageRestrictedWriteTest {

    /** The patch dispatcher bean of the restricted sample entity. */
    private static final String PATCH_BEAN = "payrollPatchCommandDispatcher";

    /** The bulk dispatcher bean of the restricted sample entity. */
    private static final String BULK_BEAN = "payrollBulkCommandDispatcher";

    /** The name of the parameter providing the application's command validator. */
    private static final String VALIDATORS = "commandValidators";

    /** The lookup of the application's command validator as the generated binding writes it. */
    private static final String VALIDATOR_LOOKUP = VALIDATORS + ".getIfAvailable(";

    /** The restricted-field check as the generated binding writes it. */
    private static final String SALARY_RULE = "RestrictedFieldWrite(\"salary\"";

    @Test
    void shouldCheckRestrictedFieldAsTheConsumerPrincipalWhenPatching() {

        final MethodSpec bean = bean(PATCH_BEAN, true);

        assertThat(bean.code.toString()).contains(SALARY_RULE).contains("MessagingPrincipal::anonymous).roles()");
    }

    @Test
    void shouldHandPatchTheChecksEveryWriteGetsAndLeaveItsPartialnessToTheCheck() {

        final MethodSpec bean = bean(PATCH_BEAN, true);

        assertThat(bean.parameters).extracting(parameter -> parameter.name).contains(VALIDATORS);
        assertThat(bean.code.toString()).contains(SALARY_RULE).contains(VALIDATOR_LOOKUP);
    }

    @Test
    void shouldAcceptEveryFieldOfPatchWhenTheEntityRestrictsNothing() {

        final MethodSpec bean = bean(PATCH_BEAN, false);

        assertThat(bean.code.toString()).doesNotContain("RestrictedFieldWrite").doesNotContain("CommandFieldAccess");
    }

    @Test
    void shouldCheckEveryBulkItemForRestrictedFieldsAndConstraints() {

        final MethodSpec bean = bean(BULK_BEAN, true);

        assertThat(bean.parameters).extracting(parameter -> parameter.name).contains(VALIDATORS);
        assertThat(bean.code.toString()).contains(SALARY_RULE).contains(VALIDATOR_LOOKUP);
    }

    private static MethodSpec bean(final String name, final boolean restricted) {

        final BulkConfig bulk = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
        final TypeSpec config = new ReactiveMessageConsumerConfigGenerator(
            RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.reactiveMessaging(), restricted), bulk,
            RestrictedWriteFixtures.PROCESSOR_NAME).generate().typeSpec;
        return config.methodSpecs.stream().filter(method -> name.equals(method.name)).findFirst().orElseThrow();
    }
}
