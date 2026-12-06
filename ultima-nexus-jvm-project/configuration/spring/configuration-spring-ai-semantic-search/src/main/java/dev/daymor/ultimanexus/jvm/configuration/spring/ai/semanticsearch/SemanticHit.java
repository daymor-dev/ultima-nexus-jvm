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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import org.jspecify.annotations.Nullable;

/**
 * One ranked item of a semantic search.
 *
 * @param  <T>   the item type of the collection.
 * @param  id    the identifier the item was embedded under.
 * @param  score the similarity, higher is closer, or {@code null} for a keyword hit that has none.
 * @param  item  the item, as the collection's own scoped lookup returned it.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record SemanticHit<T>(String id, @Nullable Double score, T item) {}
