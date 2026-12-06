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
 * Verifies the bulk message dispatcher bean checks restricted fields and
 * restores the tenant exactly as the single-item dispatcher bean does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessageBulkRestrictedWriteTest {

    /** The generated bulk dispatcher bean's name. */
    private static final String BULK_DISPATCHER_BEAN = "payrollBulkCommandDispatcher";

    /** The principal parameter every binding receives. */
    private static final String PRINCIPAL = "principal";

    @Test
    void shouldCheckTheRestrictedFieldAsTheConsumerPrincipalWhenTheEntityRestrictsWrite() {

        final String code = bulkBean(true).code.toString();

        assertThat(code).contains("RestrictedFieldWrite(\"salary\"").contains("MessagingPrincipal::anonymous).roles()");
    }

    @Test
    void shouldReceiveTheConsumerPrincipalWhenTheEntityRestrictsWrite() {

        assertThat(bulkBean(true).parameters).extracting(parameter -> parameter.name).contains(PRINCIPAL);
    }

    @Test
    void shouldActAsTheConsumerPrincipalWithoutRestrictingWhenTheEntityRestrictsNothing() {

        final MethodSpec bean = bulkBean(false);

        assertThat(bean.parameters).extracting(parameter -> parameter.name).contains(PRINCIPAL, "principalBinder");
        assertThat(bean.code.toString()).contains(".actingAs(principalBinder.getIfAvailable(")
            .doesNotContain("RestrictedFieldWrite");
    }

    @Test
    void shouldRestoreTheMessageTenantForTheBatch() {

        assertThat(bulkBean(false).code.toString()).contains("tenantBinder.getIfAvailable(");
    }

    @Test
    void shouldBundleTheLimitsAndTheSemanticIntoTheDispatchPolicy() {

        assertThat(bulkBean(false).code.toString()).contains("BulkDispatchPolicy(bulkProperties.toBulkLimits()");
    }

    private static MethodSpec bulkBean(final boolean restricted) {

        final TypeSpec config = new MessageConsumerConfigGenerator(
            RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), restricted), saveAllOnly(),
            RestrictedWriteFixtures.PROCESSOR_NAME).generate().typeSpec;
        return config.methodSpecs.stream()
            .filter(method -> BULK_DISPATCHER_BEAN.equals(method.name))
            .findFirst()
            .orElseThrow();
    }

    private static BulkConfig saveAllOnly() {

        return new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
    }
}
