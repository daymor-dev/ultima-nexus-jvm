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

/**
 * Finds the rows other subjects granted a subject read access to, on a blocking stack.
 *
 * <p>
 * The blocking peer of {@link ReactiveGrantLookup}. A read grant ({@code @OwnedBy(readableVia = ...)}) lives in
 * rows of another entity: a share names the invited subject and the row it opens. The scope a request is
 * resolved with needs the identifiers those rows point at, and the lookup is asked every time a scope is
 * resolved, so revoking a grant, or moving it out of the status it holds in, takes effect on the next request.
 * </p>
 *
 * <p>
 * More than one lookup may be registered, one per store the application's grant entities live in; each
 * answers for the grants it {@link #supports(OwnershipPolicy.ReadGrant) supports}.
 * </p>
 *
 * {@snippet :
 *
 * List<Object> playlists = lookup.grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPolicy.ReadGrant
 * @see    ReactiveGrantLookup
 * @since  0.9.0
 */
public interface OwnershipGrantLookup {

    /**
     * Whether this lookup reads the table of the grant entity the grant names.
     *
     * @param  grant the declared grant.
     * @return       {@code true} when this lookup answers for the grant.
     */
    boolean supports(OwnershipPolicy.ReadGrant grant);

    /**
     * The identifiers of the owned rows the grant opens to the subject.
     *
     * @param  grant   the declared grant.
     * @param  subject the subject, as the grant entity stores it.
     * @return         the identifiers, empty when the subject holds no grant.
     */
    List<Object> grantedTargets(OwnershipPolicy.ReadGrant grant, Object subject);

    /**
     * The preview fields of the owned rows with the given identifiers, read from the owned entity's table.
     *
     * <p>
     * Only the identifier and the grant's {@link OwnershipPolicy.ReadGrant#previewFields() preview fields} are
     * read, so a field outside the preview is never returned.
     * </p>
     *
     * @param  grant the declared grant.
     * @param  ids   the identifiers {@link #grantedTargets} answered.
     * @return       one row per identifier found, its values in the order of the preview fields.
     */
    List<OwnershipPreviewRow> targetFields(OwnershipPolicy.ReadGrant grant, List<Object> ids);
}
