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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Focused unit tests for {@link ValidationGroupsControllerSupport}.
 * The helper is exercised against a synthetic class builder rather
 * than the full controller pipeline so each branch is asserted
 * independently of the surrounding controller code.
 */
class ValidationGroupsControllerSupportTest {

    /** First group FQN, used for the single-group case. */
    private static final String ON_CREATE = "com.example.groups.OnCreate";

    /** Second group FQN used for the multi-group case. */
    private static final String ON_UPDATE = "com.example.groups.OnUpdate";

    /** Rendered opening of a {@code @Validated} list starting with the default group. */
    private static final String VALIDATED_DEFAULT_PREFIX
        = "@org.springframework.validation.annotation.Validated({jakarta.validation.groups.Default.class, ";

    /** Rendered class literal of the framework's create group. */
    private static final String REQUIRED_ON_CREATE_FQN
        = "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate.class";

    /** The class-literal suffix of a rendered group. */
    private static final String CLASS_SUFFIX = ".class";

    /** Asserted import line for {@link #ON_CREATE}. */
    private static final String ON_CREATE_IMPORT = "import com.example.groups.OnCreate;";

    @Test
    void shouldEmitNothingWhenNoGroupsConfigured() {

        final String rendered = renderWithGroups(List.of());

        assertThat(rendered).doesNotContain("@Validated");
    }

    @Test
    void shouldEmitSingleGroupBareWhenOneGroupConfigured() {

        final String rendered = renderWithGroups(List.of(ON_CREATE));

        assertThat(rendered).contains(ON_CREATE_IMPORT)
            .contains("import org.springframework.validation.annotation.Validated;")
            .contains("@Validated(OnCreate.class)")
            .doesNotContain("@Validated({");
    }

    @Test
    void shouldEmitGroupArrayWhenMultipleGroupsConfigured() {

        final String rendered = renderWithGroups(List.of(ON_CREATE, ON_UPDATE));

        assertThat(rendered).contains(ON_CREATE_IMPORT)
            .contains("import com.example.groups.OnUpdate;")
            .contains("@Validated({OnCreate.class, OnUpdate.class})");
    }

    @Test
    void shouldEmitGroupedSaveAndUpdateOverridesWhenGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadataWithGroups(List.of(ON_CREATE)), CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(GroupsFixture.render(builder))
            .contains("@Validated({OnCreate.class, RequiredOnCreate.class}) @RequestBody final ")
            .contains("return MvcControllerSave.super.save(body);")
            .contains("updateById(@PathVariable(\"id\") final UUID id, @Validated(OnCreate.class) @RequestBody final ")
            .contains("return MvcControllerUpdateById.super.updateById(id, body, ifMatch, ifUnmodifiedSince);");
    }

    @Test
    void shouldKeepAnExistingHandlerWhenAnEarlierWeaveOverrodeIt() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder()
            .addMethod(
                MethodSpec.methodBuilder(WriteOverrideMethods.SAVE_METHOD).addModifiers(Modifier.PUBLIC).build());

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadataWithGroups(List.of(ON_CREATE)), CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(builder.methodSpecs).extracting(method -> method.name)
            .containsExactly(WriteOverrideMethods.SAVE_METHOD, WriteOverrideMethods.UPDATE_BY_ID_METHOD);
    }

    @Test
    void shouldEmitNoOverrideWhenNoGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, GroupsFixture.metadataWithGroups(List.of()),
            CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(builder.methodSpecs).isEmpty();
    }

    @Test
    void shouldEmitOnlyTheEnabledHandlersWhenGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadataWithGroups(List.of(ON_CREATE)), CrudOperationSet.of("SAVE"), BulkConfig.disabled());

        assertThat(builder.methodSpecs).extracting(method -> method.name)
            .containsExactly(WriteOverrideMethods.SAVE_METHOD);
    }

    @Test
    void shouldBindCreateGroupsOnSaveOnlyWhenOnlyCreateGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadata(new ValidationGroupsConfig(List.of(), List.of(ON_CREATE), List.of())),
            CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(bodyAnnotation(builder, WriteOverrideMethods.SAVE_METHOD))
            .isEqualTo(VALIDATED_DEFAULT_PREFIX + REQUIRED_ON_CREATE_FQN + ", " + ON_CREATE + CLASS_SUFFIX + "})");
        assertThat(bodyAnnotation(builder, WriteOverrideMethods.UPDATE_BY_ID_METHOD))
            .isEqualTo("@jakarta.validation.Valid");
    }

    @Test
    void shouldBindReplaceGroupsOnUpdateOnlyWhenOnlyReplaceGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder,
            GroupsFixture.metadata(new ValidationGroupsConfig(List.of(), List.of(), List.of(ON_UPDATE))),
            CrudOperationSet.all(), BulkConfig.disabled());

        assertThat(bodyAnnotation(builder, WriteOverrideMethods.UPDATE_BY_ID_METHOD))
            .isEqualTo(VALIDATED_DEFAULT_PREFIX + ON_UPDATE + CLASS_SUFFIX + "})");
        assertThat(bodyAnnotation(builder, WriteOverrideMethods.SAVE_METHOD)).doesNotContain(ON_UPDATE);
    }

    @Test
    void shouldNotStampTheClassWhenOnlyPerOperationGroupsConfigured() {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();

        ValidationGroupsControllerSupport.addClassLevelValidated(builder,
            GroupsFixture.metadata(new ValidationGroupsConfig(List.of(), List.of(ON_CREATE), List.of(ON_UPDATE))));

        assertThat(builder.annotations).isEmpty();
    }

    private static String bodyAnnotation(final TypeSpec.Builder builder, final String methodName) {

        final MethodSpec method = builder.methodSpecs.stream()
            .filter(candidate -> methodName.equals(candidate.name))
            .findFirst()
            .orElseThrow();
        final ParameterSpec body = method.parameters.stream()
            .filter(parameter -> WriteOverrideParameters.BODY_PARAM.equals(parameter.name))
            .findFirst()
            .orElseThrow();
        return body.annotations.getFirst().toString();
    }

    private static String renderWithGroups(final List<String> groups) {

        final TypeSpec.Builder builder = GroupsFixture.controllerBuilder();
        ValidationGroupsControllerSupport.addClassLevelValidated(builder, GroupsFixture.metadataWithGroups(groups));
        return GroupsFixture.render(builder);
    }
}
