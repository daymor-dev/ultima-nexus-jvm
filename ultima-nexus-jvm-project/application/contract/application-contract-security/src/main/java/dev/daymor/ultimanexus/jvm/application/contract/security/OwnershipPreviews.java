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

import java.util.List;
import java.util.Optional;

/**
 * The rows a subject may preview but not read, on a blocking stack.
 *
 * <p>
 * A read grant that declares a preview ({@code @ReadGrant(previewValues = ..., previewFields = ...)}) lets the
 * subject it names read the preview fields of a row while the grant row is in a preview state, and the whole row
 * once the grant is open. This answers for the first case only: a row the subject already reads in full through
 * any grant of the policy is not part of its previews. Nothing but the identifier and the preview fields is returned.
 * </p>
 *
 * {@snippet :
 *
 * List<OwnershipPreviewRow> inbox = previews.list(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPolicy.ReadGrant
 * @since  0.9.0
 */
public interface OwnershipPreviews {

    /**
     * The rows the caller may preview.
     *
     * @param  policy the owned entity's policy.
     * @return        the previews, empty when the caller is not signed in or holds no preview.
     */
    List<OwnershipPreviewRow> list(OwnershipPolicy policy);

    /**
     * The preview of one row.
     *
     * @param  policy the owned entity's policy.
     * @param  id     the identifier of the owned row.
     * @return        the preview, empty when the caller may not preview that row.
     */
    Optional<OwnershipPreviewRow> find(OwnershipPolicy policy, Object id);
}
