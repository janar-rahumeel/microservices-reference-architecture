/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.core.config.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class OutboxMeterBinder implements MeterBinder {

    private static final String METRIC_NAME = "application.outbox.oldest.event.age";
    private static final String OLDEST_EVENT_AGE_SQL = """
            SELECT COALESCE(EXTRACT(EPOCH FROM NOW() - MIN(publication_date)), 0)
            FROM event_publication
            """;

    private final JdbcClient jdbcClient;

    private volatile double oldestEventAge = Double.NaN;

    @Override
    public void bindTo(MeterRegistry meterRegistry) {
        Gauge.builder(METRIC_NAME, this, outboxMeterBinder -> outboxMeterBinder.oldestEventAge)
                .description("Age of the oldest domain event not yet confirmed by the broker")
                .baseUnit("seconds")
                .register(meterRegistry);
    }

    @Scheduled(fixedDelayString = "${application.outbox.metrics-refresh-interval}")
    void refresh() {
        try {
            oldestEventAge = jdbcClient.sql(OLDEST_EVENT_AGE_SQL).query(Double.class).single();
        } catch (DataAccessException e) {
            oldestEventAge = Double.NaN;
            log.warn("Oldest outbox event age could not be read", e);
        }
    }

}
