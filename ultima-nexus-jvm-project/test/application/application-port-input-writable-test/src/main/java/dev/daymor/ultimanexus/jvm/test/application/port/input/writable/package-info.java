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
 * Vendor-neutral test contracts for write-side input ports.
 *
 * <p>
 * Provides {@code Contract} interfaces with {@code @Test} default
 * methods that verify implementations of {@code InputPortSave},
 * {@code InputPortUpdateById}, {@code InputPortDeleteById}, and
 * {@code InputPortApplyPatchById} against their documented
 * observable behaviour, without binding the test to any particular
 * framework (Spring, JPA, etc.). Concrete test classes supply the
 * port under test and the small set of template-method fixtures
 * (new model, persisted model, missing id, patch factory) via the
 * {@link
 * dev.daymor.ultimanexus.jvm.test.application.port.input.writable.InputPortWritableTestBase
 * InputPortWritableTestBase} parent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.application.port.input.writable;

import org.jspecify.annotations.NullMarked;
