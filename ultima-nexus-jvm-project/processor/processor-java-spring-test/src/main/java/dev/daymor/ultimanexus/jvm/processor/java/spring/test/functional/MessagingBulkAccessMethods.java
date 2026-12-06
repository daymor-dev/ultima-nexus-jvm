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

import java.util.StringJoiner;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Emits the {@code FTMessagingBulkTest} template-method overrides on a generated
 * {@code {Entity}MessagingFT} for a {@code @Bulk} + {@code @ExposeMessaging}
 * entity.
 *
 * <p>
 * The bulk suite drives a batch {@code saveAll} then a {@code deleteAllById} over
 * messaging, so it needs a JSON-array save payload and its item count. Both come
 * from the same neutral save body the write suite uses, wrapped as a fixed-size
 * array. The suite applies only when both bulk consumers are generated.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MessagingBulkAccessMethods {

    /** How many items the generated bulk save-all payload carries. */
    private static final int BULK_BATCH_SIZE = 3;

    private MessagingBulkAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the bulk message suite applies — the entity is
     * message-driven and both a save-all and a delete-all consumer are generated,
     * so the round-trip can persist a batch and then delete it by id.
     *
     * <p>
     * The bulk consumers are generated only for an entity that persists through
     * JPA and has not withheld the bulk variants with
     * {@link BulkDeliverySemantic#NONE}, so the gate mirrors both conditions: a
     * store-free relay enabling {@code @Bulk} has no bulk consumer to drive.
     * </p>
     *
     * @param  metadata   the entity metadata
     * @param  bulkConfig the resolved {@code @Bulk} block
     * @return            {@code true} when the bulk message suite applies
     */
    static boolean applies(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        return metadata.adapterPlan().hasMessagingInput()
            && metadata.adapterPlan().hasJpaOutput()
            && metadata.adapterPlan().bulkDelivery() != BulkDeliverySemantic.NONE
            && bulkConfig.operations().contains(BulkOperation.SAVE_ALL)
            && bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID);
    }

    /**
     * Adds the bulk save-payload and batch-size overrides when the suite applies.
     *
     * @param typeBuilder the messaging FT class builder
     * @param metadata    the entity metadata
     * @param bulkConfig  the resolved {@code @Bulk} block
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BulkConfig bulkConfig) {

        if (!applies(metadata, bulkConfig)) {

            return;
        }
        addPayloadAndSize(typeBuilder, metadata);
    }

    /**
     * Adds the bulk save-payload and batch-size overrides of a reactive message-driven entity, whose gate is
     * {@link ReactiveMessagingSuiteGates#bulkCarried(EntityMetadata, BulkConfig)}.
     *
     * @param typeBuilder the reactive messaging FT class builder
     * @param metadata    the entity metadata
     */
    static void addReactive(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        addPayloadAndSize(typeBuilder, metadata);
    }

    // Each item of the batch is a row of its own: items repeating one unique value could not all be saved.
    private static void addPayloadAndSize(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        final StringJoiner items = new StringJoiner(",", "[", "]");

        for (int row = 0; row < BULK_BATCH_SIZE; row++) {

            items.add(CommandPrincipalSuite.saveBody(metadata, row));
        }
        typeBuilder.addMethod(stringGetter("getMessagingBulkSavePayload", items.toString()));
        typeBuilder.addMethod(MethodSpec.methodBuilder("getMessagingBulkSize")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $L", BULK_BATCH_SIZE)
            .build());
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
