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
 * Emitters for the generated frontend test tiers.
 *
 * <p>
 * The {@link
 * dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.FrontendLogicUnitTestEmitter}
 * produces the presentation-independent logic unit test, the {@link
 * dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.FrontendRenderTestEmitter}
 * the Vaadin browserless render test, and the {@link
 * dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.FrontendFunctionalTestEmitter}
 * the htmx full-stack functional test. All three derive their assertions from the
 * shared neutral {@code FrontendViewModel} the views were emitted from.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import org.jspecify.annotations.NullMarked;
