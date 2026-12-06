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

import org.jspecify.annotations.Nullable;

/**
 * The request bodies the suites for a parent created with its children send.
 *
 * {@snippet :
 *
 * ChildrenCreationSamples samples
 *     = new ChildrenCreationSamples("{\"name\":\"A\"}", "{\"title\":\"B\"}", "{}", "title");
 * }
 *
 * @param  parentJson        a valid parent create body.
 * @param  childJson         a valid child create body, naming no parent.
 * @param  invalidChildJson  a child create body breaking a constraint, or {@code null} when the child has none.
 * @param  invalidChildField the field that body breaks, or {@code null}.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
record ChildrenCreationSamples(
    String parentJson, String childJson, @Nullable String invalidChildJson, @Nullable String invalidChildField) {}
