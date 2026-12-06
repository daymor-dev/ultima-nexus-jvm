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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import com.squareup.javapoet.TypeName;

/**
 * Carrier for a typed record component of an entity's generated
 * {@code {Entity}FilterRequest}.
 *
 * <p>
 * Produced by {@link QueryRequestComponents} and consumed both by
 * {@link QueryRequestRecordGenerator} (which emits the record) and by any
 * generator that needs to enumerate the filter's wire components — for example
 * a typed client flattening the filter into query parameters.
 * </p>
 *
 * @param  name       the component name (for example
 *                    {@code nameEq}).
 * @param  type       the component Java type.
 * @param  operator   the operator label this component
 *                    represents — drives the criterion-emission
 *                    branch.
 * @param  dottedPath the dotted property path (for example
 *                    {@code company.name}) used as the criterion
 *                    field key.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record QueryRequestComponent(String name, TypeName type, String operator, String dottedPath) {}
