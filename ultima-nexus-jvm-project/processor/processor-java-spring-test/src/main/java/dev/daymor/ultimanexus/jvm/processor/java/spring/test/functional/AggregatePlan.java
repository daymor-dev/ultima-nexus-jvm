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

import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

/**
 * The resolved recipe the {@code FTAggregateTest} emitter uses to seed
 * a deterministic dataset and pin the expected aggregate counts.
 *
 * <p>
 * The dataset varies {@link #groupByField()} across
 * {@link #groupValueOne()} and {@link #groupValueTwo()} (two distinct
 * values — {@code String} literals or {@code enum} constants),
 * yielding two group buckets. When {@link #filterField()} is non-null
 * a separate plain {@code String} filterable scalar anchors the
 * filter-composition test; when {@code null} that test is skipped.
 * </p>
 *
 * @param  groupByField  the {@code @Groupable} field to group by
 * @param  groupValueOne the first distinct group value, as a code
 *                       literal ({@code "GroupAlpha"} or
 *                       {@code Status.ACTIVE})
 * @param  groupValueTwo the second distinct group value
 * @param  groupWireOne  the first group value as it is written in a
 *                       JSON request body ({@code GroupAlpha} or
 *                       {@code ACTIVE}), for a store seeded over HTTP
 * @param  groupWireTwo  the second group value as it is written in a
 *                       JSON request body
 * @param  filterField   the plain {@code String} filterable scalar
 *                       (distinct from the group-by field) the
 *                       composition test narrows by, or {@code null}
 *                       when none is available
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record AggregatePlan(
    String groupByField, CodeBlock groupValueOne, CodeBlock groupValueTwo, String groupWireOne, String groupWireTwo,
    @Nullable String filterField) {}
