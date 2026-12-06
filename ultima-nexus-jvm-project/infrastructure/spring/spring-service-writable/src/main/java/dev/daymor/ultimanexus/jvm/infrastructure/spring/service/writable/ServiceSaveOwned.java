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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.io.Serializable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Creates a row on an entity declaring row ownership, deciding the owner rather
 * than accepting one.
 *
 * <p>
 * Narrowing reads is only half of row ownership, and the other half was missing on
 * both stacks. A caller who cannot <em>see</em> another subject's rows could still
 * <em>create</em> one under their name — the row then invisible to its creator and
 * unexplained to the person it was filed under — or omit the owner and store the
 * shared row every permitted reader sees.
 * </p>
 *
 * <p>
 * The owner is stamped from the caller's own scope when the request named none, and
 * checked when it did. The stamp is skipped for a caller permitted to write shared
 * rows: for them an omitted owner plausibly means "shared", and stamping it would
 * quietly make the common row private to whoever created it. A named owner is never
 * rewritten — silently making a foreign one the caller's own would answer
 * {@code 201} for something other than what was asked, so it is refused instead.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Object ownerOf(final Note model) {
 *
 *     return model.owner();
 * }
 *
 * @Override
 * public Note withOwner(final Note model, final Object owner) {
 *
 *     return new Note(model.id(), model.text(), (String) owner);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceSave
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceSaveOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceSave<I, M>, ServiceOwnedWrites<M> {

    /**
     * Stamps the owner, refuses a row the caller may not own, and saves.
     *
     * @param  model The model as the request supplied it.
     * @return       The saved model.
     */
    @Override
    @Transactional
    default M save(final M model) {

        return ServiceSave.super.save(claimed(model));
    }

    /**
     * Stamps the owner, refuses a row the caller may not own, and saves, reporting
     * the stored version.
     *
     * @param  model The model as the request supplied it.
     * @return       The saved model and its version.
     */
    @Override
    @Transactional
    default VersionedResult<M> saveVersioned(final M model) {

        return ServiceSave.super.saveVersioned(claimed(model));
    }
}
