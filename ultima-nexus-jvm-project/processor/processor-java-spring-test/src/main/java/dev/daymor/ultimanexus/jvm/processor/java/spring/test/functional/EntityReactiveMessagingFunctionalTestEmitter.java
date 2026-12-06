/*
 * Copyright (C) 2026 daymor.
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;

/**
 * Emits {@code {Entity}MessagingFT} for a reactive message-driven entity over R2DBC - the reactive peer of
 * {@link EntityMessagingFunctionalTestEmitter}.
 *
 * <p>
 * A {@code @ExposeReactiveMessaging} entity is written by feeding an {@code EventMessage} into the generated
 * {@code Function<Flux<Message>, Mono<Void>>} beans through a {@code TestChannelBinder}. The blocking suites assert
 * over a JDBC {@code DataSource}, which an R2DBC application does not have, so this emitter produces a test that reads
 * the table back through the application's own {@code DatabaseClient}. It carries the suites the reactive consumers
 * support: the write suite (save, update and delete each land in the table), the {@code @Events} suite (each command
 * publishes its lifecycle event after commit) and the business-action suite (the save function seeds a row, then each
 * messaging-command action with a {@code String} parameter is sent as a message and the persisted row must carry the
 * mutated value), the restore suite (a soft-deleting, restorable entity is deleted out of view by message and restored
 * back into it), the patch suite (a patch message changes one text column of a seeded row), the bulk suite (a
 * {@code saveAll} batch lands and a {@code deleteAll} batch removes it) and the bulk update suite (an {@code updateAll}
 * batch replaces a seeded row). A reactive function swallows a refused message instead of failing the sender, so the
 * patch and update-all suites prove their command by the changed value. For a soft-deleting
 * entity the delete assertion of the write suite counts the visible rows, because a soft delete keeps the row.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = EntityReactiveMessagingFunctionalTestEmitter.emit(metadata, bulkConfig, "proc.Name", profile);
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityMessagingFunctionalTestEmitter
 * @see    MessagingActionAccessMethods
 * @see    MessagingSuiteGates
 * @since  0.9.0
 */
public final class EntityReactiveMessagingFunctionalTestEmitter {

    /** The suffix appended to the entity name for the generated messaging test class. */
    private static final String MESSAGING_FT_SUFFIX = "MessagingFT";

    /** The {@code @SpringBootTest} {@code properties} member name. */
    private static final String PROPERTIES_MEMBER = "properties";

    /** The {@code @Import} member name. */
    private static final String VALUE_MEMBER = "value";

    /** The Spring Cloud Stream function-definition property, without its function list. */
    private static final String FUNCTION_DEFINITION_PREFIX = "spring.cloud.function.definition=";

    /** The save function operation suffix, which seeds the row an action is driven against. */
    private static final String SAVE = "Save";

    /** The update function operation suffix. */
    private static final String UPDATE = "Update";

    /** The delete function operation suffix. */
    private static final String DELETE = "Delete";

    /** The patch function operation suffix. */
    private static final String PATCH = "Patch";

    /** The restore function operation suffix. */
    private static final String RESTORE = "Restore";

    /** The bulk save-all function operation suffix. */
    private static final String SAVE_ALL = "SaveAll";

    /** The bulk update-all function operation suffix. */
    private static final String UPDATE_ALL = "UpdateAll";

    /** The bulk delete-all function operation suffix. */
    private static final String DELETE_ALL = "DeleteAll";

    /** A single class-literal annotation member value. */
    private static final String CLASS_LITERAL = "$T.class";

    /** The test binder input field name. */
    private static final String INPUT_FIELD = "input";

    /** The serializer field name. */
    private static final String SERIALIZER_FIELD = "serializer";

    /** The consumer-failure recorder field name. */
    private static final String FAILURE_RECORDER_FIELD = "failureRecorder";

    /** The after-commit event recorder field name. */
    private static final String EVENT_RECORDER_FIELD = "eventRecorder";

    /** The reactive client field name. */
    private static final String DATABASE_CLIENT_FIELD = "databaseClient";

    private EntityReactiveMessagingFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the reactive messaging functional test, or {@code null} when no reactive messaging suite applies.
     *
     * @param  metadata      the entity metadata
     * @param  bulkConfig    the resolved {@code @Bulk} block
     * @param  processorName the processor name stamped on the generated class
     * @param  profile       the resolved test-profile configuration
     * @return               the file, or {@code null} when no suite applies
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (!anySuiteApplies(metadata, bulkConfig)) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final String prefix = NamingConventions.decapitalize(metadata.entitySimpleName());
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + MESSAGING_FT_SUFFIX)
            .addJavadoc("Functional test for {@link $T} driven over the reactive messaging transport.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(springBootTest(metadata, bulkConfig, prefix))
            .addAnnotation(importConfigs(metadata))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterfaces(mixins(metadata, bulkConfig));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        addFields(typeBuilder, metadata);
        addHooks(typeBuilder, metadata, bulkConfig, prefix);
        MessagingActionAccessMethods.addAll(typeBuilder, metadata);

        if (MessagingLookupAccessMethods.applies(metadata)) {

            MessagingLookupAccessMethods.addAll(typeBuilder, metadata);
        }

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static boolean anySuiteApplies(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        return MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)
            || MessagingActionAccessMethods.appliesReactive(metadata)
            || ReactiveMessagingSuiteGates.restoreCarried(metadata)
            || ReactiveMessagingSuiteGates.patchCarried(metadata)
            || ReactiveMessagingSuiteGates.bulkCarried(metadata, bulkConfig)
            || ReactiveMessagingSuiteGates.bulkUpdateCarried(metadata, bulkConfig)
            || MessagingLookupAccessMethods.applies(metadata);
    }

    private static List<ClassName> mixins(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        final List<ClassName> interfaces = new ArrayList<>();

        if (MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_WRITE_TEST);
        }

        if (MessagingSuiteGates.reactiveEventsCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_EVENTS_TEST);
        }

        if (MessagingActionAccessMethods.appliesReactive(metadata)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_ACTION_TEST);
        }

        if (ReactiveMessagingSuiteGates.restoreCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_RESTORE_TEST);
        }

        if (ReactiveMessagingSuiteGates.patchCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_PATCH_TEST);
        }

        if (ReactiveMessagingSuiteGates.bulkCarried(metadata, bulkConfig)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_BULK_TEST);
        }

        if (ReactiveMessagingSuiteGates.bulkUpdateCarried(metadata, bulkConfig)) {

            interfaces.add(SpringTestClassNames.FT_REACTIVE_MESSAGING_BULK_UPDATE_TEST);
        }
        interfaces.addAll(MessagingLookupAccessMethods.mixins(metadata));
        return interfaces;
    }

    private static
        AnnotationSpec springBootTest(final EntityMetadata metadata, final BulkConfig bulkConfig, final String prefix) {

        final List<String> functions = new ArrayList<>();
        functions.add(prefix + SAVE);

        if (MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)) {

            functions.add(prefix + UPDATE);
            functions.add(prefix + DELETE);
        }

        if (ReactiveMessagingSuiteGates.restoreCarried(metadata)) {

            if (!functions.contains(prefix + DELETE)) {

                functions.add(prefix + DELETE);
            }
            functions.add(prefix + RESTORE);
        }

        if (MessagingActionAccessMethods.appliesReactive(metadata)) {

            functions.addAll(MessagingActionAccessMethods.consumerNames(metadata, prefix));
        }
        functions.addAll(patchAndBulkFunctions(metadata, bulkConfig, prefix));

        if (MessagingLookupAccessMethods.applies(metadata)) {

            functions.add(MessagingLookupAccessMethods.consumerName(prefix));
        }
        final AnnotationSpec.Builder annotation = SuiteWebStack.servingEntity(metadata.adapterPlan())
            .springBootTest()
            .addMember(PROPERTIES_MEMBER, "$S", FUNCTION_DEFINITION_PREFIX + String.join(";", functions));

        for (final String property: CommandPrincipalSuite.principalProperties(metadata,
            CommandPrincipalSuite.MESSAGING_NAME_PROPERTY, CommandPrincipalSuite.MESSAGING_ROLES_PROPERTY)) {

            annotation.addMember(PROPERTIES_MEMBER, "$S", property);
        }
        return annotation.build();
    }

    private static List<String> patchAndBulkFunctions(
        final EntityMetadata metadata, final BulkConfig bulkConfig, final String prefix) {

        final List<String> functions = new ArrayList<>();

        if (ReactiveMessagingSuiteGates.patchCarried(metadata)) {

            functions.add(prefix + PATCH);
        }

        if (ReactiveMessagingSuiteGates.bulkCarried(metadata, bulkConfig)) {

            functions.add(prefix + SAVE_ALL);
            functions.add(prefix + DELETE_ALL);
        }

        if (ReactiveMessagingSuiteGates.bulkUpdateCarried(metadata, bulkConfig)) {

            functions.add(prefix + UPDATE_ALL);
        }
        return functions;
    }

    private static AnnotationSpec importConfigs(final EntityMetadata metadata) {

        final AnnotationSpec.Builder annotation = AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.TEST_CHANNEL_BINDER_CONFIGURATION)
            .addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.MESSAGING_FAILURE_RECORDER_TEST_CONFIG);

        if (MessagingSuiteGates.reactiveEventsCarried(metadata)) {

            annotation.addMember(VALUE_MEMBER, CLASS_LITERAL, SpringTestClassNames.EVENT_RECORDER_TEST_CONFIG);
        }
        return annotation.build();
    }

    private static void addFields(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        typeBuilder.addField(autowired(SpringTestClassNames.INPUT_DESTINATION, INPUT_FIELD));
        typeBuilder.addField(autowired(serializerType(), SERIALIZER_FIELD));
        typeBuilder.addField(autowired(SpringTestClassNames.MESSAGING_FAILURE_RECORDER, FAILURE_RECORDER_FIELD));
        typeBuilder.addField(autowired(SpringTestClassNames.DATABASE_CLIENT, DATABASE_CLIENT_FIELD));

        if (MessagingSuiteGates.reactiveEventsCarried(metadata)) {

            typeBuilder.addField(autowired(SpringTestClassNames.FT_EVENT_RECORDER, EVENT_RECORDER_FIELD));
        }
    }

    private static void addHooks(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BulkConfig bulkConfig,
        final String prefix) {

        typeBuilder.addMethod(getter("getInput", SpringTestClassNames.INPUT_DESTINATION, INPUT_FIELD));
        typeBuilder.addMethod(getter("getMessageSerializer", serializerType(), SERIALIZER_FIELD));
        typeBuilder.addMethod(
            getter("getFailureRecorder", SpringTestClassNames.MESSAGING_FAILURE_RECORDER, FAILURE_RECORDER_FIELD));
        typeBuilder.addMethod(getter("getDatabaseClient", SpringTestClassNames.DATABASE_CLIENT, DATABASE_CLIENT_FIELD));
        typeBuilder.addMethod(stringGetter("getEntityType", metadata.entitySimpleName() + "Entity"));
        typeBuilder.addMethod(stringGetter("getConsumerPrefix", prefix));
        final String savePayload = CommandPrincipalSuite.saveBody(metadata);
        typeBuilder.addMethod(stringGetter("getSavePayload", savePayload));
        typeBuilder.addMethod(stringGetter("getTableName", NamingConventions.toSnakeCase(metadata.entitySimpleName())));

        EntityMessagingFunctionalTestEmitter.addTenantHook(typeBuilder, metadata);

        if (MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)) {

            typeBuilder.addMethod(EntityMessagingFunctionalTestEmitter.updatePayloadMethod(savePayload));
        }

        if (metadata.softDelete()) {

            // A soft delete keeps the row with its marker set, so the write suite's delete assertion counts the
            // rows a default read would still see rather than every row in the table.
            typeBuilder.addMethod(MethodSpec.methodBuilder("remainingRowCount")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(long.class)
                .addStatement("return visibleRowCount()")
                .build());
        }

        if (MessagingSuiteGates.reactiveEventsCarried(metadata)) {

            typeBuilder
                .addMethod(getter("getEventRecorder", SpringTestClassNames.FT_EVENT_RECORDER, EVENT_RECORDER_FIELD));
        }
        addPatchAndBulkHooks(typeBuilder, metadata, bulkConfig);
    }

    private static void addPatchAndBulkHooks(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BulkConfig bulkConfig) {

        if (ReactiveMessagingSuiteGates.patchCarried(metadata)) {

            final ReactiveMessagingMutation mutation = ReactiveMessagingMutation.of(metadata).orElseThrow();
            typeBuilder.addMethod(stringGetter("getMessagingPatchBody", mutation.patchBody()));
            typeBuilder.addMethod(stringGetter("getMessagingMutatedValue", mutation.mutatedValue()));
        }

        if (ReactiveMessagingSuiteGates.bulkCarried(metadata, bulkConfig)) {

            MessagingBulkAccessMethods.addReactive(typeBuilder, metadata);
        }

        if (ReactiveMessagingSuiteGates.bulkUpdateCarried(metadata, bulkConfig)) {

            final ReactiveMessagingMutation mutation = ReactiveMessagingMutation.of(metadata).orElseThrow();
            typeBuilder.addMethod(EntityMessagingFunctionalTestEmitter
                .updatePayloadMethod("getMessagingBulkUpdatePayload", mutation.mutatedPayload()));
            typeBuilder.addMethod(stringGetter("getMessagingBulkUpdatedValue", mutation.mutatedValue()));
        }
    }

    private static TypeName serializerType() {

        return ParameterizedTypeName.get(SpringTestClassNames.BASE_SERIALIZER, ClassName.get(String.class));
    }

    private static FieldSpec autowired(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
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
