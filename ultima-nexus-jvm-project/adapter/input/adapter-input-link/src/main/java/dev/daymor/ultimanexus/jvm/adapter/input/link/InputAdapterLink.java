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

package dev.daymor.ultimanexus.jvm.adapter.input.link;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for the link / unlink vocabulary on a join
 * entity.
 *
 * <p>
 * {@code InputAdapterLink} bridges an external interface (for
 * example, a REST controller) to the {@link InputPortLink} input
 * port. {@link Adaptable} pipelines convert the inbound request
 * (typically a path-variable pair {@code (ownerId, targetId)})
 * to the framework {@link LinkRequest} value, and convert the
 * resulting void / boolean signal to the outbound wire format.
 * </p>
 *
 * {@snippet :
 * public class CompanyTagInputAdapter
 *     implements
 *     InputAdapterLink<LinkPathParams, CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId, ResponseEntity<?>> {
 *
 *     @Override
 *     public InputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> getInputPortLink() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public
 *         Adaptable<LinkPathParams, LinkRequest<CompanyEntity, TagEntity, CompanyTagId>, ResponseEntity<?>>
 *         linkInputAdapters() {
 *
 *         return Adaptable.from(LinkPathParams::toLinkRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<Void, ResponseEntity<?>, ResponseEntity<?>> linkOutputAdapters() {
 *
 *         return Adaptable.from(ignored -> ResponseEntity.noContent().build());
 *     }
 * }
 * }
 *
 * @param  <IN>  The inbound request type carrying owner / target /
 *               key information.
 * @param  <O>   The owner entity type.
 * @param  <T>   The target entity type.
 * @param  <J>   The join entity type, identifiable by {@code K}.
 * @param  <K>   The composite-key type.
 * @param  <OUT> The outbound response type.
 * @author       Malcolm Rozé
 * @see          InputPortLink
 * @since        0.9.0
 */
public interface InputAdapterLink<IN, O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable, OUT> {

    /**
     * Returns the input port used to perform the link / unlink
     * vocabulary.
     *
     * @return The input port; never {@code null}.
     */
    InputPortLink<O, T, J, K> getInputPortLink();

    /**
     * Returns the input adapter pipeline that translates the
     * inbound request into a framework {@link LinkRequest}.
     *
     * @return The link input-side pipeline.
     */
    Adaptable<IN, LinkRequest<O, T, K>, OUT> linkInputAdapters();

    /**
     * Returns the output adapter pipeline producing the no-content
     * response after a successful link.
     *
     * @return The link output-side pipeline.
     */
    Adaptable<Void, OUT, OUT> linkOutputAdapters();

    /**
     * Returns the input adapter pipeline that translates an
     * inbound request into the composite key targeted by the
     * unlink operation.
     *
     * @return The unlink input-side pipeline.
     */
    Adaptable<IN, K, OUT> unlinkInputAdapters();

    /**
     * Returns the output adapter pipeline producing the no-content
     * response after a successful unlink.
     *
     * @return The unlink output-side pipeline.
     */
    Adaptable<Void, OUT, OUT> unlinkOutputAdapters();

    /**
     * Returns the input adapter pipeline that translates an
     * inbound request into the composite key checked by the
     * existsLink operation.
     *
     * @return The existsLink input-side pipeline.
     */
    Adaptable<IN, K, OUT> existsLinkInputAdapters();

    /**
     * Returns the output adapter pipeline that maps the
     * existence flag to the outbound response type.
     *
     * @return The existsLink output-side pipeline.
     */
    Adaptable<Boolean, OUT, OUT> existsLinkOutputAdapters();

    /**
     * Performs the link operation by routing the request through
     * the adapter pipelines.
     *
     * @param  request The inbound request.
     * @return         The outbound response.
     */
    default OUT link(final IN request) {

        return Adaptable.adaptProcess(request, linkInputAdapters(), linkOutputAdapters(), this::performLink);
    }

    /**
     * Performs the unlink operation by routing the request
     * through the adapter pipelines.
     *
     * @param  request The inbound request.
     * @return         The outbound response.
     */
    default OUT unlink(final IN request) {

        return Adaptable.adaptProcess(request, unlinkInputAdapters(), unlinkOutputAdapters(), this::performUnlink);
    }

    /**
     * Performs the existsLink operation by routing the request
     * through the adapter pipelines.
     *
     * @param  request The inbound request.
     * @return         The outbound response.
     */
    default OUT existsLink(final IN request) {

        return Adaptable.adaptProcess(request, existsLinkInputAdapters(), existsLinkOutputAdapters(),
            this::performExistsLink);
    }

    /**
     * Invokes the input port to materialise the link.
     *
     * @param  link The link request.
     * @return      Always {@code null}.
     */
    default Void performLink(final LinkRequest<O, T, K> link) {

        getInputPortLink().link(link.owner(), link.target());
        return null;
    }

    /**
     * Invokes the input port to remove the link.
     *
     * @param  key The composite key.
     * @return     Always {@code null}.
     */
    default Void performUnlink(final K key) {

        getInputPortLink().unlink(key);
        return null;
    }

    /**
     * Invokes the input port to test the link's existence.
     *
     * @param  key The composite key.
     * @return     {@code true} when the link is present.
     */
    default Boolean performExistsLink(final K key) {

        return getInputPortLink().existsLink(key);
    }
}
