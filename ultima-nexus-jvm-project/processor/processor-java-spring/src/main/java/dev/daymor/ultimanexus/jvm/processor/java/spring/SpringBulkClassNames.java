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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * String-based {@link ClassName} constants for the framework's
 * bulk runtime types referenced by the code generators.
 *
 * <p>
 * Kept in a sibling helper of {@link SpringClassNames} so the
 * generator-side dependency surface on the bulk infrastructure
 * stays narrow and self-documenting, and so the broader
 * {@code SpringClassNames} catalog does not grow past its
 * 1000-line file-length cap.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec.builder(SpringBulkClassNames.BULK_TRANSACTION_EXECUTOR, "bulkTransactionExecutor").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames
 * @since  0.9.0
 */
@Internal
public final class SpringBulkClassNames {

    /** Package of the framework's bulk service infrastructure. */
    private static final String SVC_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk";

    /** {@code BulkTransactionExecutor} demarcating the bulk transaction boundary. */
    public static final ClassName BULK_TRANSACTION_EXECUTOR = ClassName.get(SVC_BULK, "BulkTransactionExecutor");

    private SpringBulkClassNames() {

        // Not instantiable
    }
}
