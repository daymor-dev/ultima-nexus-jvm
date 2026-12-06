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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobConfigGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobGeneratorConfig.BatchColumn;

/**
 * Emits the batch stack — the {@code {Entity}BatchJob} Spring Batch
 * configuration and the {@code {Entity}BatchController} triggers — for an
 * entity whose resolved {@link BatchConfig} carries at least one job.
 *
 * <p>
 * The coordinator resolves every entity-specific type the generators need up
 * front — the request / response DTO types, the domain type, the
 * {@code {Entity}Service} and {@code {Entity}DtoMapper} bean types, whether the
 * DTO topology collapses onto the domain, and the domain-to-response mapper
 * method — so the {@link BatchJobConfigGenerator} and
 * {@link BatchControllerGenerator} consume ready {@link ClassName} references.
 * It runs after the file-storage coordinator and produces no files when the
 * batch configuration is empty.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new BatchCoordinator(metadata, processorName, batchConfig).generate();
 * }
 *
 * @param  metadata      the entity metadata carrying a batch annotation.
 * @param  processorName the processor name forwarded to each generator.
 * @param  config        the resolved batch configuration.
 * @author               Malcolm Rozé
 * @see                  BatchJobConfigGenerator
 * @see                  BatchControllerGenerator
 * @since                0.9.0
 */
record BatchCoordinator(EntityMetadata metadata, String processorName, BatchConfig config) {

    /** The service bean-name suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /**
     * Generates the batch stack, or an empty list when no batch job is
     * configured.
     *
     * @return the generated batch Java files.
     */
    List<JavaFile> generate() {

        if (!config.enabled()) {

            return List.of();
        }
        final DtoTypology typology = metadata.naming().dtoTypology();
        final ClassName domainType = DomainTypes.domainOf(metadata);

        final BatchJobConfigGenerator jobGenerator = new BatchJobConfigGenerator(
            new BatchJobGeneratorConfig(metadata.packageName(), metadata.entitySimpleName(), config.jobs(),
                DomainTypes.requestOf(metadata), DomainTypes.responseOf(metadata), domainType, serviceType(),
                mapperType(typology), typology.responseMapperMethod(), typology.isSame(), csvColumns(), processorName));

        final BatchControllerGenerator controllerGenerator
            = new BatchControllerGenerator(new BatchControllerGeneratorConfig(metadata.packageName(),
                metadata.entitySimpleName(), metadata.restPath(), config.jobs(), processorName));

        return List.of(jobGenerator.generate(), controllerGenerator.generate());
    }

    private ClassName serviceType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
    }

    private @Nullable ClassName mapperType(final DtoTypology typology) {

        if (typology.isSame()) {

            return null;
        }
        return typology.dtoMapperType();
    }

    private List<BatchColumn> csvColumns() {

        final List<BatchColumn> columns = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() || property.isEmbeddable() || property.isAutoEmbeddable()) {

                continue;
            }
            columns.add(new BatchColumn(property.fieldName(), property.type()));
        }
        return columns;
    }
}
