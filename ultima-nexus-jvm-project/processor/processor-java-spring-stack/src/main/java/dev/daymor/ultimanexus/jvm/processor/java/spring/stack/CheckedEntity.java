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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * One entity as every {@link EntityCheck} sees it, whatever front end resolved it: the language-neutral metadata,
 * the declaration it was read from, and the declared parts the metadata keeps only in resolved form.
 *
 * {@snippet :
 *
 * CheckedEntity entity = new CheckedEntity(StackFrontEnd.JAVA_STACK, type, metadata, declaredProperties,
 *     detections.businessKeyConfig(), new StackPreconditions.Surfaces(queryConfig, bulkConfig, historyConfig));
 * }
 *
 * @param  frontEnd            the front end that resolved the entity, which decides the checks it runs.
 * @param  source              the entity declaration, diagnostics are anchored on it.
 * @param  metadata            the resolved entity metadata.
 * @param  declaredProperties  the properties as declared, before collection reads no owning side serves are taken
 *                             off; the relationship notes describe what was declared.
 * @param  declaredBusinessKey the business key as declared, before it is matched against the properties.
 * @param  surfaces            the resolved query, bulk and history surfaces the {@link CheckScope#STACK} checks read.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record CheckedEntity(
    StackFrontEnd frontEnd, SourceType source, EntityMetadata metadata, List<PropertyDescriptor> declaredProperties,
    BusinessKeyConfig declaredBusinessKey, StackPreconditions.Surfaces surfaces) {

    /**
     * Copies the declared properties so the checked view cannot change under the checks.
     *
     * @param frontEnd            the front end that resolved the entity.
     * @param source              the entity declaration.
     * @param metadata            the resolved entity metadata.
     * @param declaredProperties  the properties as declared.
     * @param declaredBusinessKey the business key as declared.
     * @param surfaces            the resolved surfaces.
     */
    public CheckedEntity {

        declaredProperties = List.copyOf(declaredProperties);
    }

    /**
     * Returns the entity as checked by a front end that generates no server stack and so runs no
     * {@link CheckScope#STACK} check: its surfaces are the disabled ones, which nothing reads.
     *
     * {@snippet :
     *
     * CheckedEntity entity
     *     = CheckedEntity.withoutStack(StackFrontEnd.FRONTEND_ONLY, type, metadata, declaredProperties, businessKey);
     * }
     *
     * @param  frontEnd            the front end that resolved the entity.
     * @param  source              the entity declaration.
     * @param  metadata            the resolved entity metadata.
     * @param  declaredProperties  the properties as declared.
     * @param  declaredBusinessKey the business key as declared.
     * @return                     the checked entity.
     */
    public static CheckedEntity withoutStack(
        final StackFrontEnd frontEnd, final SourceType source, final EntityMetadata metadata,
        final List<PropertyDescriptor> declaredProperties, final BusinessKeyConfig declaredBusinessKey) {

        return new CheckedEntity(frontEnd, source, metadata, declaredProperties, declaredBusinessKey,
            new StackPreconditions.Surfaces(QueryConfig.disabled(), BulkConfig.disabled(), HistoryConfig.disabled()));
    }
}
