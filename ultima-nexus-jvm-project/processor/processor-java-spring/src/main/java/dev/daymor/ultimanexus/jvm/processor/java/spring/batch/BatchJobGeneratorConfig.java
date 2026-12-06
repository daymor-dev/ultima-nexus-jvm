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

package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;

/**
 * The inputs the {@link BatchJobConfigGenerator} needs to emit the
 * {@code {Entity}BatchJob} configuration.
 *
 * <p>
 * The coordinator resolves every entity-specific type up front — the request /
 * response DTO types, the domain type, the {@code {Entity}Service} and
 * {@code {Entity}DtoMapper} bean types, whether the DTO topology collapses onto
 * the domain ({@link #sameTopology()}), and the mapper method that maps a domain
 * model to a response DTO — so the generator emits ready {@link ClassName}
 * references and never re-derives a name. The {@link #jobs()} list carries the
 * resolved job specs to generate, and {@link #csvColumns()} names the scalar
 * fields the delimited file reader / writer and the SQL row mapper bind, in
 * declaration order.
 * </p>
 *
 * @param  packageName          the entity package the configuration is emitted
 *                              into.
 * @param  entitySimpleName     the entity simple name.
 * @param  jobs                 the resolved job specs to generate.
 * @param  requestType          the import / load / drain DTO type.
 * @param  responseType         the export DTO type.
 * @param  domainType           the domain model type.
 * @param  serviceType          the generated {@code {Entity}Service} bean type.
 * @param  mapperType           the generated {@code {Entity}DtoMapper} bean
 *                              type, or {@code null} when the topology is same.
 * @param  responseMapperMethod the mapper method mapping domain to response,
 *                              empty when the topology is same.
 * @param  sameTopology         whether request / response collapse onto the
 *                              domain type.
 * @param  csvColumns           the scalar field names, in declaration order.
 * @param  processorName        the processor name for the {@code @Generated}
 *                              marker.
 * @author                      Malcolm Rozé
 * @see                         BatchJobConfigGenerator
 * @since                       0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record BatchJobGeneratorConfig(
    String packageName, String entitySimpleName, List<BatchJobSpec> jobs, ClassName requestType, ClassName responseType,
    ClassName domainType, ClassName serviceType, @Nullable ClassName mapperType, String responseMapperMethod,
    boolean sameTopology, List<BatchColumn> csvColumns, String processorName) {

    /**
     * Canonical constructor applying order-preserving defensive copies and
     * enforcing non-null required components.
     *
     * @param packageName          the entity package.
     * @param entitySimpleName     the entity simple name.
     * @param jobs                 the job specs.
     * @param requestType          the request DTO type.
     * @param responseType         the response DTO type.
     * @param domainType           the domain type.
     * @param serviceType          the service bean type.
     * @param mapperType           the mapper bean type, or {@code null}.
     * @param responseMapperMethod the domain-to-response mapper method.
     * @param sameTopology         whether the topology is same.
     * @param csvColumns           the scalar business columns bound by the
     *                             delimited file reader / writer, in
     *                             declaration order (id excluded).
     * @param processorName        the processor name.
     */
    public BatchJobGeneratorConfig {

        Objects.requireNonNull(requestType, "requestType");
        Objects.requireNonNull(responseType, "responseType");
        Objects.requireNonNull(domainType, "domainType");
        Objects.requireNonNull(serviceType, "serviceType");
        jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
        csvColumns = Collections.unmodifiableList(new ArrayList<>(csvColumns));
    }

    /**
     * A scalar business column bound by the delimited file reader / writer.
     *
     * @param name the column / DTO-component name.
     * @param type the column's Java type, driving the {@code FieldSet} read.
     */
    public record BatchColumn(String name, TypeName type) {}
}
