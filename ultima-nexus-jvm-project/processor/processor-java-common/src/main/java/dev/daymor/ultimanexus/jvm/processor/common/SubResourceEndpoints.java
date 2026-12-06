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

package dev.daymor.ultimanexus.jvm.processor.common;

/**
 * The endpoints a controller serving one entity's rows under another's path
 * generates.
 *
 * <p>
 * Which are owed depends on both sides of the relationship — a
 * {@code SUB_RESOURCE} on the side holding the key, reads declared on the
 * inverse collection — and which can be served depends on the read surfaces the
 * serving entity generates. The coordinator settles both before any code is
 * emitted, so a generator only ever writes what it was told can compile.
 * </p>
 *
 * {@snippet :
 *
 * SubResourceEndpoints endpoints = new SubResourceEndpoints(true, true, false);
 *
 * // GET /albums/{albumId}/tracks and GET /albums/{albumId}/tracks/count, no POST
 * }
 *
 * @param  list   whether the paged listing is generated.
 * @param  count  whether the {@code /count} endpoint is generated.
 * @param  create whether creating a row under the parent is generated.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record SubResourceEndpoints(boolean list, boolean count, boolean create) {

    /**
     * Returns the endpoints a child's to-one owes its parent's path: those
     * its own {@code SUB_RESOURCE} declares, and the reads the parent declared
     * on the inverse collection, each only where the child can serve it.
     *
     * @param  toParent the child's to-one relationship to the parent.
     * @param  surfaces the read surfaces the child generates.
     * @param  findsAll whether the child generates its find-all operation.
     * @return          the endpoints to generate.
     */
    public static SubResourceEndpoints forToOne(
        final RelationshipDescriptor toParent, final QuerySurfaces surfaces, final boolean findsAll) {

        final InverseReads inverse = toParent.inverseReads();
        final boolean listable = surfaces.filtered() && findsAll;
        final boolean list = listable && (toParent.subResource() && toParent.find() || inverse.find());

        return new SubResourceEndpoints(list, surfaces.counted() && inverse.count(), toParent.subResource());
    }

    /**
     * Returns the endpoints a many-to-many owner owes the reads its target
     * declared on the inverse side, each only where the owner can serve it.
     *
     * @param  toTarget the owner's many-to-many to the target.
     * @param  surfaces the read surfaces the owner generates.
     * @param  findsAll whether the owner generates its find-all operation.
     * @return          the endpoints to generate.
     */
    public static SubResourceEndpoints forInverseLink(
        final RelationshipDescriptor toTarget, final QuerySurfaces surfaces, final boolean findsAll) {

        final InverseReads inverse = toTarget.inverseReads();

        return new SubResourceEndpoints(inverse.find() && surfaces.filtered() && findsAll,
            inverse.count() && surfaces.counted(), false);
    }

    /**
     * Returns whether any endpoint is generated at all.
     *
     * @return whether the controller has anything to serve.
     */
    public boolean any() {

        return list || count || create;
    }
}
