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

/**
 * Vendor-neutral primitives for projection codegen — resolving
 * {@code @Queryable(projections = {...})} into per-projection
 * descriptors and building the JPQL constructor-expression query
 * strings the generated repositories carry.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionLeafCatalogue}
 * maps each entity leaf to a dotted entity-graph path;
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionEndpointNaming}
 * derives the REST path segments;
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.SourceProjectionConfigReader}
 * produces a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig}
 * of
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor}s
 * carrying ordered
 * {@link dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionColumn}
 * select expressions in {@code <alias>.<leaf>} form. Backend-
 * specific generators (Spring, ...) consume these — the package
 * itself has no persistence- or web-framework dependency.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.projection;

import org.jspecify.annotations.NullMarked;
