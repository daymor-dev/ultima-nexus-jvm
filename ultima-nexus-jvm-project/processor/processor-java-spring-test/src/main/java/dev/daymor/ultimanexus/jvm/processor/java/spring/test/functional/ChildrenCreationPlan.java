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

import com.squareup.javapoet.ClassName;

/**
 * What the suites for a parent created with its children run against.
 *
 * {@snippet :
 *
 * ChildrenCreationPlan plan
 *     = new ChildrenCreationPlan("/shelves", "with-books", "shelf", "books", shelfEntity, samples);
 * }
 *
 * @param  parentRestPath the parent's REST path.
 * @param  segment        the path segment of the request after it.
 * @param  parentField    the member holding the parent.
 * @param  collection     the member holding the children.
 * @param  parentEntity   the parent's persistence entity.
 * @param  samples        the request bodies.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
record ChildrenCreationPlan(
    String parentRestPath, String segment, String parentField, String collection, ClassName parentEntity,
    ChildrenCreationSamples samples) {}
