/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Declares that a tune is enqueued for its genre when it is created or updated, which is all it takes to switch the
 * trigger on.
 *
 * {@snippet :
 *
 * EnrichmentTrigger<TuneEntity> trigger = new TuneGenreTrigger().tuneGenresOnSave();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class TuneGenreTrigger {

    /**
     * Enqueues a created or updated tune; the source decides whether it still lacks a genre.
     *
     * @return the trigger.
     */
    @Bean
    EnrichmentTrigger<TuneEntity> tuneGenresOnSave() {

        return EnrichmentTrigger.onCreate(TuneGenreSource.NAME, TuneEntity.class, TuneEntity::getId)
            .alsoOn(EventType.UPDATED);
    }
}
