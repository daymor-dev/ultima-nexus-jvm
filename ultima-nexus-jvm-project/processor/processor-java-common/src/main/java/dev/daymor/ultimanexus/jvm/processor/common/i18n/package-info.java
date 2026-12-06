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
 * Translation-template generation for annotation processors.
 *
 * <p>
 * A generated frontend shows two kinds of words: the framework's own chrome, whose
 * keys the framework can enumerate itself, and the application's entity and field
 * names, which only the processor knows because they come from the annotations. The
 * writer here emits the second kind as a ready-to-translate properties template, so
 * a consumer adding a language starts from a complete file rather than discovering
 * keys one missing label at a time.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import org.jspecify.annotations.NullMarked;
