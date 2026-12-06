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
 * Functional test interfaces exercising the generated frontend end-to-end.
 *
 * <p>
 * A generated {@code {Entity}FrontendFT} composes {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.frontend.FTFrontendFullstackTest}
 * to drive the generated views against a running application over a real
 * database: the htmx form create renders the persisted row in the server-side
 * list, and the entity's view binding reads and deletes real data. The generator
 * supplies the neutral {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.frontend.FrontendCreateForm}
 * describing which fields to submit and the derived UI path; the mixin's default
 * tests assert the render-and-remove contract both generated backends present.
 * </p>
 *
 * <p>
 * A declared {@code @GeneratePage} binds to no entity, so its generated
 * {@code {Page}FrontendFT} composes {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.frontend.FTPageHtmxTest}
 * instead: it requests the page's htmx route and asserts the declared title,
 * content blocks and embedded-entity sections render.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.frontend;

import org.jspecify.annotations.NullMarked;
