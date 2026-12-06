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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.persistence.TariffService;

/**
 * Supplies the reader and writer the {@link Tariff} custom batch job runs
 * through.
 *
 * <p>
 * The {@code @BatchJob} on {@link Tariff} names these beans; the framework
 * generates the chunk step around them and the trigger that launches it. The
 * reader serves a fixed rate card and the writer saves each rate through the
 * entity's save use case, so a refresh lands in the tariff collection like any
 * {@code POST} would.
 * </p>
 *
 * {@snippet :
 *
 * // POST /tariffs/batch/tariffrefresh runs the step over these two beans.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class TariffRefreshBatchConfig {

    /**
     * Reads the rate card the refresh job loads.
     *
     * <p>
     * A list reader is exhausted after one run, so it is step-scoped: every
     * launch reads the card afresh.
     * </p>
     *
     * @return the rate-card reader, one per job run
     */
    @Bean
    @StepScope
    public ListItemReader<TariffModel> tariffRefreshReader() {

        return new ListItemReader<>(List.of(rate("NL-DE", "EUR"), rate("NL-US", "USD"), rate("NL-JP", "JPY")));
    }

    /**
     * Writes each read rate through the tariff save use case.
     *
     * @param  tariffs the generated tariff service carrying the save use case
     * @return         the writer saving every rate of a chunk
     */
    @Bean
    public ItemWriter<TariffModel> tariffRefreshWriter(final TariffService tariffs) {

        return chunk -> chunk.getItems().forEach(tariffs::save);
    }

    private static TariffModel rate(final String lane, final String currency) {

        return TariffModel.builder().lane(lane).currency(currency).build();
    }
}
