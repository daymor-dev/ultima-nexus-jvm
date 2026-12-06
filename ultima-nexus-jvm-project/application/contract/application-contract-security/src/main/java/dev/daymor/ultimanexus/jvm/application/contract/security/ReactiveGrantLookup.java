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
 * Finds the rows other subjects granted a subject read access to, on a reactive
 * stack.
 *
 * <p>
 * A read grant ({@code @OwnedBy(readableVia = ...)}) lives in rows of another
 * entity: a share names the invited subject and the row it opens. The scope a
 * request is resolved with needs the identifiers those rows point at, and the
 * lookup is asked on every request, so revoking a grant, or moving it out of
 * the status it holds in, takes effect on the next one.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Object> playlists = lookup.grantedTargets(grant, "bob");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPolicy.ReadGrant
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveGrantLookup {

    /**
     * The identifiers of the owned rows the grant opens to the subject.
     *
     * @param  grant   the declared grant.
     * @param  subject the subject, as the grant entity stores it.
     * @return         the identifiers, empty when the subject holds no grant.
     */
    Flow.Publisher<Object> grantedTargets(OwnershipPolicy.ReadGrant grant, Object subject);
}
