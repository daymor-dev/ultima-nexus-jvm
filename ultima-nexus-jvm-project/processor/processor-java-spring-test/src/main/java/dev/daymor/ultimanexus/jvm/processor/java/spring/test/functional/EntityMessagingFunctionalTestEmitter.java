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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;

/**
 * Emits {@code {Entity}MessagingFT} — the functional test for a message-driven
 * entity that publishes no HTTP controller.
 *
 * <p>
 * A {@code @ExposeMessaging} entity is written by feeding an {@code EventMessage}
 * into the generated Spring Cloud Stream consumers through a
 * {@code TestChannelBinder}, so its functional test cannot use the HTTP client
 * the {@link EntityFunctionalTestEmitter} builds. This emitter produces a
 * messaging-shaped test instead: a {@code @SpringBootTest} that names the carried
 * consumers in {@code spring.cloud.function.definition}, imports the test binder,
 * and implements the {@code FTMessaging*} suites over an autowired
 * {@code InputDestination}. A persisting entity's suites assert each write
 * against its table: the write suite runs when the inbound write lifecycle —
 * save, update and delete — is carried over messaging, and patch and restore add
 * their own suites when carried. A store-free entity that relays each command as
 * a published event has no table, so its relay suites assert the event instead.
 * An {@code @Events} entity whose write lifecycle is carried also asserts each
 * command publishes its lifecycle event after commit.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityFunctionalTestEmitter
 * @since  0.9.0
 */
public final class EntityMessagingFunctionalTestEmitter {

    /** The suffix appended to the entity name for the generated messaging test class. */
    private static final String MESSAGING_FT_SUFFIX = "MessagingFT";

    /** The {@code @SpringBootTest} {@code properties} member name. */
    private static final String PROPERTIES_MEMBER = "properties";

    /** The {@code @Import} {@code value}-style member name. */
    private static final String VALUE_MEMBER = "value";

    /** The Spring Cloud Stream function-definition property, without its consumer list. */
    private static final String FUNCTION_DEFINITION_PREFIX = "spring.cloud.function.definition=";

    /** The save consumer operation suffix. */
    private static final String SAVE = "Save";

    /** The update consumer operation suffix. */
    private static final String UPDATE = "Update";

    /** The delete consumer operation suffix. */
    private static final String DELETE = "Delete";

    /** The restore consumer operation suffix. */
    private static final String RESTORE = "Restore";

    /** The patch consumer operation suffix. */
    private static final String PATCH = "Patch";

    /** The save-all consumer operation suffix. */
    private static final String SAVE_ALL = "SaveAll";

    /** The delete-all consumer operation suffix. */
    private static final String DELETE_ALL = "DeleteAll";

    /** The test binder input field name. */
    private static final String INPUT_FIELD = "input";

    /** The serializer field name. */
    private static final String SERIALIZER_FIELD = "serializer";

    /** The data source field name. */
    private static final String DATA_SOURCE_FIELD = "dataSource";

    /** The after-commit event recorder field name. */
    private static final String EVENT_RECORDER_FIELD = "eventRecorder";

    /** Field holding the consumer-failure recorder every messaging suite checks. */
    private static final String FAILURE_RECORDER_FIELD = "failureRecorder";

    /** Parameter carrying the target id into the generated update payload. */
    private static final String ID_PARAMETER = "id";

    /** A single class-literal annotation member value. */
    private static final String CLASS_LITERAL = "$T.class";

    private EntityMessagingFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the messaging functional test for a message-driven entity, or
     * {@code null} when no inbound messaging surface applies.
     *
     * @param  metadata      the entity metadata
     * @param  bulkConfig    the resolved {@code @Bulk} block, gating the bulk
     *                       message suite
     * @param  processorName the processor name stamped on the generated class
     * @param  profile       the resolved test-profile configuration
     * @param  round         the round's declarations, a link target is resolved
     *                       from
     * @return               the file, or {@code null} when no messaging write
     *                       surface applies
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final RoundDeclarations round) {

        if (!anySuiteApplies(metadata, bulkConfig, round)) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final String prefix = NamingConventions.decapitalize(metadata.entitySimpleName());
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + MESSAGING_FT_SUFFIX)
            .addJavadoc("Functional test for {@link $T} driven over the messaging transport.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(springBootTest(metadata, bulkConfig, prefix, round))
            .addAnnotation(importConfigs(metadata))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterfaces(mixins(metadata, bulkConfig, round));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        addFields(typeBuilder, metadata);
        addHooks(typeBuilder, metadata, bulkConfig, prefix);
        MessagingActionAccessMethods.addAll(typeBuilder, metadata);
        MessagingLinkAccessMethods.addAll(typeBuilder, metadata, round);

        if (MessagingLookupAccessMethods.applies(metadata)) {

            MessagingLookupAccessMethods.addAll(typeBuilder, metadata);
        }

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static boolean anySuiteApplies(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final RoundDeclarations round) {

        return MessagingSuiteGates.writeLifecycleCarried(metadata)
            || MessagingRelayAccessMethods.applies(metadata)
            || MessagingBulkAccessMethods.applies(metadata, bulkConfig)
            || MessagingActionAccessMethods.applies(metadata)
            || MessagingLinkAccessMethods.applies(metadata, round)
            || MessagingLookupAccessMethods.applies(metadata);
    }

    private static AnnotationSpec springBootTest(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final String prefix,
        final RoundDeclarations round) {

        final AnnotationSpec.Builder annotation = SuiteWebStack.servingEntity(metadata.adapterPlan())
            .springBootTest()
            .addMember(PROPERTIES_MEMBER, "$S",
                FUNCTION_DEFINITION_PREFIX + functionDefinition(metadata, bulkConfig, prefix, round));

        for (final String property: CommandPrincipalSuite.principalProperties(metadata,
            CommandPrincipalSuite.MESSAGING_NAME_PROPERTY, CommandPrincipalSuite.MESSAGING_ROLES_PROPERTY)) {

            annotation.addMember(PROPERTIES_MEMBER, "$S", property);
        }

        if (MessagingRelayAccessMethods.applies(metadata)) {

            annotation.addMember(PROPERTIES_MEMBER, "$S", MessagingRelayAccessMethods.IN_PROCESS_EVENTS_PROPERTY);
        }
        return annotation.build();
    }

    private static String functionDefinition(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final String prefix,
        final RoundDeclarations round) {

        final List<String> consumers = new ArrayList<>();

        if (MessagingSuiteGates.writeLifecycleCarried(metadata)) {

            consumers.add(prefix + SAVE);
            consumers.add(prefix + UPDATE);
            consumers.add(prefix + DELETE);
        }

        if (MessagingSuiteGates.restoreCarried(metadata)) {

            consumers.add(prefix + RESTORE);
        }

        if (MessagingSuiteGates.patchCarried(metadata)) {

            consumers.add(prefix + PATCH);
        }

        if (MessagingBulkAccessMethods.applies(metadata, bulkConfig)) {

            consumers.add(prefix + SAVE_ALL);
            consumers.add(prefix + DELETE_ALL);
        }
        consumers.addAll(MessagingRelayAccessMethods.consumerNames(metadata, prefix));
        consumers.addAll(MessagingActionAccessMethods.consumerNames(metadata, prefix));
        consumers.addAll(MessagingLinkAccessMethods.consumerNames(metadata, prefix, round));

        if (MessagingLookupAccessMethods.applies(metadata)) {

            consumers.add(MessagingLookupAccessMethods.consumerName(prefix));
            addSaveOnce(consumers, prefix);
        }
        return String.join(";", consumers);
    }

    // The lookup suite seeds its row with a save message, so the save consumer is bound even when the write lifecycle
    // suite, which binds it too, does not apply.
    private static void addSaveOnce(final List<String> consumers, final String prefix) {

        if (!consumers.contains(prefix + SAVE)) {

            consumers.add(prefix + SAVE);
        }
    }

    private static AnnotationSpec importConfigs(final EntityMetadata metadata) {

        final AnnotationSpec.Builder annotation = AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.TEST_CHANNEL_BINDER_CONFIGURATION)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.MESSAGING_FAILURE_RECORDER_TEST_CONFIG);

        if (MessagingRelayAccessMethods.applies(metadata)) {

            annotation.addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.RELAY_EVENT_RECORDER_TEST_CONFIG);
        }

        if (MessagingSuiteGates.eventsCarried(metadata)) {

            annotation.addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.EVENT_RECORDER_TEST_CONFIG);
        }
        return annotation.build();
    }

    private static List<ClassName> mixins(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final RoundDeclarations round) {

        final List<ClassName> interfaces = new ArrayList<>();

        if (MessagingSuiteGates.writeLifecycleCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_WRITE_TEST);
        }

        if (MessagingSuiteGates.eventsCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_EVENTS_TEST);
        }

        if (MessagingSuiteGates.patchCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_PATCH_TEST);
        }
        interfaces.addAll(MessagingRelayAccessMethods.mixins(metadata));

        if (MessagingSuiteGates.restoreCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_RESTORE_TEST);
        }

        if (MessagingBulkAccessMethods.applies(metadata, bulkConfig)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_BULK_TEST);
        }

        if (MessagingActionAccessMethods.applies(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_ACTION_TEST);
        }

        if (MessagingLinkAccessMethods.applies(metadata, round)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_LINK_TEST);
        }
        interfaces.addAll(MessagingLookupAccessMethods.mixins(metadata));
        return interfaces;
    }

    private static void addFields(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        typeBuilder.addField(autowired(SpringTestClassNames.INPUT_DESTINATION, INPUT_FIELD));
        typeBuilder.addField(autowired(serializerType(), SERIALIZER_FIELD));
        typeBuilder.addField(autowired(SpringTestClassNames.MESSAGING_FAILURE_RECORDER, FAILURE_RECORDER_FIELD));

        if (MessagingSuiteGates.assertableOverTable(metadata)) {

            typeBuilder.addField(autowired(SpringTestClassNames.DATA_SOURCE, DATA_SOURCE_FIELD));
        }

        if (MessagingSuiteGates.eventsCarried(metadata)) {

            typeBuilder.addField(autowired(SpringTestClassNames.FT_EVENT_RECORDER, EVENT_RECORDER_FIELD));
        }
    }

    private static void addHooks(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BulkConfig bulkConfig,
        final String prefix) {

        final String savePayload = CommandPrincipalSuite.saveBody(metadata);
        typeBuilder.addMethod(getter("getInput", SpringTestClassNames.INPUT_DESTINATION, INPUT_FIELD));
        typeBuilder.addMethod(getter("getMessageSerializer", serializerType(), SERIALIZER_FIELD));
        typeBuilder.addMethod(
            getter("getFailureRecorder", SpringTestClassNames.MESSAGING_FAILURE_RECORDER, FAILURE_RECORDER_FIELD));
        typeBuilder.addMethod(stringGetter("getEntityType", metadata.entitySimpleName() + "Entity"));
        typeBuilder.addMethod(stringGetter("getConsumerPrefix", prefix));
        typeBuilder.addMethod(stringGetter("getSavePayload", savePayload));

        if (MessagingSuiteGates.assertableOverTable(metadata)) {

            typeBuilder.addMethod(getter("getDataSource", SpringTestClassNames.DATA_SOURCE, DATA_SOURCE_FIELD));
            typeBuilder
                .addMethod(stringGetter("getTableName", NamingConventions.toSnakeCase(metadata.entitySimpleName())));

            if (TenantTestBinding.recordsTenantColumn(metadata)) {

                typeBuilder.addMethod(stringGetter("getTenantColumn", TenantTestBinding.TENANT_COLUMN));
            }
        }
        addTenantHook(typeBuilder, metadata);
        MessagingRelayAccessMethods.addAll(typeBuilder, metadata, savePayload);

        if (MessagingSuiteGates.writeLifecycleCarried(metadata)) {

            typeBuilder.addMethod(updatePayloadMethod(savePayload));
        }

        if (MessagingSuiteGates.eventsCarried(metadata)) {

            typeBuilder
                .addMethod(getter("getEventRecorder", SpringTestClassNames.FT_EVENT_RECORDER, EVENT_RECORDER_FIELD));
        }

        if (MessagingSuiteGates.patchCarried(metadata)) {

            typeBuilder.addMethod(stringGetter("getMessagingPatchBody", savePayload));
        }
        MessagingBulkAccessMethods.addAll(typeBuilder, metadata, bulkConfig);
    }

    /**
     * Emits {@code getUpdatePayload(String id)}: the save payload with the target
     * id prepended, the full replacement model an {@code Updated} event carries.
     *
     * @param  savePayload the save payload JSON object literal
     * @return             the method
     */
    static MethodSpec updatePayloadMethod(final String savePayload) {

        return updatePayloadMethod("getUpdatePayload", savePayload);
    }

    /**
     * Emits an {@code (String id)} payload method named {@code methodName}: the given payload with the target id
     * prepended, the full replacement model an {@code Updated} event carries.
     *
     * @param  methodName  the name of the emitted method
     * @param  savePayload the payload JSON object literal
     * @return             the method
     */
    static MethodSpec updatePayloadMethod(final String methodName, final String savePayload) {

        final String rest;

        if (FtRequestBodyEmitter.EMPTY_JSON_OBJECT.equals(savePayload)) {

            rest = "\"}";
        } else {

            rest = "\"," + savePayload.substring(1);
        }
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addParameter(String.class, ID_PARAMETER, Modifier.FINAL)
            .addStatement("return $S + $N + $S", FtRequestBodyEmitter.idBodyPrefix(), ID_PARAMETER, rest)
            .build();
    }

    private static TypeName serializerType() {

        return ParameterizedTypeName.get(SpringTestClassNames.BASE_SERIALIZER, ClassName.get(String.class));
    }

    private static FieldSpec autowired(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    // A tenant-scoped entity's consumer writes under the tenant the message carries, so every command the suite
    // publishes carries the suite's tenant.
    static void addTenantHook(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        if (!TenantTestBinding.applies(metadata)) {

            return;
        }
        TenantTestBinding.addTenantSource(typeBuilder);
        typeBuilder.addMethod(MethodSpec.methodBuilder("getMessageTenant")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $N()", TenantTestBinding.TEST_TENANT_METHOD)
            .build());
    }

    private static MethodSpec getter(final String methodName, final TypeName type, final String field) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement("return $N", field)
            .build();
    }

    private static MethodSpec stringGetter(final String methodName, final String value) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }
}
