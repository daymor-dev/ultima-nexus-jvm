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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.concurrent.Flow;

/**
 * The rows a subject may preview but not read, on a reactive stack.
 *
 * <p>
 * The reactive peer of {@link OwnershipPreviews}: the caller is resolved from the subscriber's context, and a
 * caller who is not signed in previews nothing.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<OwnershipPreviewRow> inbox = previews.list(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPreviews
 * @since  0.9.0
 */
public interface ReactiveOwnershipPreviews {

    /**
     * The rows the caller may preview.
     *
     * @param  policy the owned entity's policy.
     * @return        the previews, empty when the caller is not signed in or holds no preview.
     */
    Flow.Publisher<OwnershipPreviewRow> list(OwnershipPolicy policy);

    /**
     * The preview of one row.
     *
     * @param  policy the owned entity's policy.
     * @param  id     the identifier of the owned row.
     * @return        the preview, empty when the caller may not preview that row.
     */
    Flow.Publisher<OwnershipPreviewRow> find(OwnershipPolicy policy, Object id);
}
