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

/**
 * The resolved recipe the {@code FTFullTextSearchTest} emitter uses to
 * seed a deterministic full-text-search dataset.
 *
 * <p>
 * The {@link #searchableField()} is a writable text field that feeds
 * the entity's {@code search_vector}. The generated seed sets it to a
 * single-mention value, a multi-mention value (which ranks higher) and
 * a non-matching value; the rank assertion reads the same field back
 * from the response.
 * </p>
 *
 * @param  searchableField the writable text field that feeds the
 *                         {@code search_vector} and anchors the seed
 *                         and rank assertion
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record FullTextSearchPlan(String searchableField) {}
