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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the bulk-create and bulk-replace overrides
 * {@link ValidationGroupsControllerSupport#addGroupedWriteOverrides} emits for
 * an entity declaring per-operation validation groups.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ValidationGroupsBulkOverridesTest {

    /** A group only a create is validated against. */
    private static final String ON_CREATE = "com.example.groups.OnCreate";

    /** A group only a replacement is validated against. */
    private static final String ON_UPDATE = "com.example.groups.OnUpdate";

    /** Rendered opening of a {@code @Validated} list starting with the default group. */
    private static final String VALIDATED_DEFAULT_PREFIX
        = "@org.springframework.validation.annotation.Validated({jakarta.validation.groups.Default.class, ";

    /** Rendered class literal of the framework's create group. */
    private static final String REQUIRED_ON_CREATE_FQN
        = "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate.class";

    /** Rendered fully qualified {@code @RequestBody}. */
    private static final String REQUEST_BODY_FQN = "@org.springframework.web.bind.annotation.RequestBody";

    /** The class-literal suffix closing a rendered group list. */
    private static final String LAST = ".class})";

    @Test
    void shouldBindCreateGroupsOnBulkCreateAndReplaceGroupsOnBulkReplaceWhenBulkEnabled() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, perOperationGroups(),
            CrudOperationSet.all(), bulkWrites());

        assertThat(envelopeAnnotations(builder, ValidationGroupsControllerSupport.SAVE_ALL_METHOD)).containsExactly(
            VALIDATED_DEFAULT_PREFIX + REQUIRED_ON_CREATE_FQN + ", " + ON_CREATE + LAST, REQUEST_BODY_FQN);
        assertThat(envelopeAnnotations(builder, ValidationGroupsControllerSupport.UPDATE_ALL_METHOD))
            .containsExactly(VALIDATED_DEFAULT_PREFIX + ON_UPDATE + LAST, REQUEST_BODY_FQN);
        assertThat(GroupsFixture.render(builder))
            .contains("return MvcControllerSaveAll.super.saveAll(request, preferHeaders, queryParams);")
            .contains("return MvcControllerUpdateAll.super.updateAll(request, preferHeaders, queryParams);");
    }

    @Test
    void shouldLeaveBulkEndpointsInheritedWhenOnlyEveryWriteGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadataWithGroups(List.of(ON_CREATE)), CrudOperationSet.all(), bulkWrites());

        assertThat(builder.methodSpecs).extracting(method -> method.name)
            .containsExactly(WriteOverrideMethods.SAVE_METHOD, WriteOverrideMethods.UPDATE_BY_ID_METHOD);
    }

    @Test
    void shouldLeaveBulkEndpointsInheritedWhenBulkDisabled() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, perOperationGroups(),
            CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(builder.methodSpecs).extracting(method -> method.name)
            .doesNotContain(ValidationGroupsControllerSupport.SAVE_ALL_METHOD,
                ValidationGroupsControllerSupport.UPDATE_ALL_METHOD);
    }

    @Test
    void shouldKeepAnExistingBulkHandlerWhenAnEarlierWeaveOverrodeIt() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder()
            .addMethod(MethodSpec.methodBuilder(ValidationGroupsControllerSupport.SAVE_ALL_METHOD)
                .addModifiers(Modifier.PUBLIC)
                .build());

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, perOperationGroups(),
            CrudOperationSet.all(), bulkWrites());

        assertThat(builder.methodSpecs).extracting(method -> method.name)
            .containsOnlyOnce(ValidationGroupsControllerSupport.SAVE_ALL_METHOD);
    }

    private static EntityMetadata perOperationGroups() {

        return GroupsFixture.metadata(new ValidationGroupsConfig(List.of(), List.of(ON_CREATE), List.of(ON_UPDATE)));
    }

    private static BulkConfig bulkWrites() {

        return new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL), BulkStrategy.PARTIAL, -1,
            -1, BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static List<String> envelopeAnnotations(final TypeSpec.Builder builder, final String methodName) {

        final MethodSpec method = builder.methodSpecs.stream()
            .filter(candidate -> methodName.equals(candidate.name))
            .findFirst()
            .orElseThrow();
        return method.parameters.getFirst().annotations.stream().map(AnnotationSpec::toString).toList();
    }
}
