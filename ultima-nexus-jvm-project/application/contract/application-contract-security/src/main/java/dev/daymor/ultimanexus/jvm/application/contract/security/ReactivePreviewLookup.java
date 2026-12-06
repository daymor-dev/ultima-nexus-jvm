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
import java.util.concurrent.Flow;

/**
 * Reads the preview fields of the rows a read grant opens, on a reactive stack.
 *
 * <p>
 * The reactive peer of {@link OwnershipGrantLookup#targetFields}: {@link ReactiveGrantLookup} finds the
 * identifiers a grant opens, this reads what a preview exposes of them. Only the identifier and the grant's
 * {@link OwnershipPolicy.ReadGrant#previewFields() preview fields} are returned.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<OwnershipPreviewRow> rows = lookup.targetFields(grant.asPreview(), ids);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveGrantLookup
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactivePreviewLookup {

    /**
     * The preview fields of the owned rows with the given identifiers.
     *
     * @param  grant the declared grant.
     * @param  ids   the identifiers the grant opened.
     * @return       one row per identifier found, its values in the order of the preview fields.
     */
    Flow.Publisher<OwnershipPreviewRow> targetFields(OwnershipPolicy.ReadGrant grant, List<Object> ids);
}
