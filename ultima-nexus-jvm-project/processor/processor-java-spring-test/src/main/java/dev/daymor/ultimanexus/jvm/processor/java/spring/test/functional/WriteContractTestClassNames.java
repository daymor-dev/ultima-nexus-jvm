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

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Class names of the functional-test mixins that assert what a create may and
 * must carry.
 *
 * <p>
 * The server owns some values and requires others: a state machine's state is
 * set by the server and changed only by a transition, and a field the row
 * cannot be stored without must be supplied on create. The generated FT mixes
 * in the suites that prove both through the HTTP surface.
 * </p>
 *
 * {@snippet :
 * interfaces.add(WriteContractTestClassNames.FT_REQUIRED_ON_CREATE_TEST);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class WriteContractTestClassNames {

    /** Framework {@code FTStateMachineTest}. */
    static final ClassName FT_STATE_MACHINE_TEST
        = ClassName.get(SpringTestClassNames.FT_ACTION_PKG, "FTStateMachineTest");

    /** Framework {@code FTStateMachineClientStateTest}. */
    static final ClassName FT_STATE_MACHINE_CLIENT_TEST
        = ClassName.get(SpringTestClassNames.FT_ACTION_PKG, "FTStateMachineClientStateTest");

    /** Framework {@code FTRequiredOnCreateTest}. */
    static final ClassName FT_REQUIRED_ON_CREATE_TEST
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTRequiredOnCreateTest");

    /** Framework {@code FTBulkSaveRequiredFieldTest}. */
    static final ClassName FT_BULK_REQUIRED_FIELD_TEST
        = ClassName.get(SpringTestClassNames.FT_WRITABLE_PKG, "FTBulkSaveRequiredFieldTest");

    private WriteContractTestClassNames() {

        // Not instantiable
    }
}
