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
package ee.geckosolutions.mra.worker.context.customer.adapter.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.worker.context.customer.application.port.ProcessedMessageRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.JDBC, boundedContext = BoundedContext.CUSTOMER)
@Repository
@RequiredArgsConstructor
public class JdbcProcessedMessageRepository implements ProcessedMessageRepository {

    private static final String REGISTER_SQL = """
            INSERT INTO processed_message (message_id, consumer_name)
            VALUES (:messageId, :consumerName)
            ON CONFLICT DO NOTHING
            """;
    private static final String DELETE_PROCESSED_BEFORE_SQL = "DELETE FROM processed_message WHERE processed_at < :instant";

    private final JdbcClient jdbcClient;

    @Override
    public boolean register(UUID messageId, String consumerName) {
        return jdbcClient.sql(REGISTER_SQL).param("messageId", messageId).param("consumerName", consumerName).update() == 1;
    }

    @Override
    public int deleteProcessedBefore(Instant instant) {
        return jdbcClient.sql(DELETE_PROCESSED_BEFORE_SQL).param("instant", Timestamp.from(instant)).update();
    }

}
