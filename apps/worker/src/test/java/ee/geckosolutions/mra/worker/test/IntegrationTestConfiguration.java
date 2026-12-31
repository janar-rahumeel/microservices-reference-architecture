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
package ee.geckosolutions.mra.worker.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import ee.geckosolutions.mra.common.test.TestContainers;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestConfiguration {

    private static final String DEFINITIONS_PATH = "/etc/rabbitmq/definitions.json";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgreSqlContainer() {
        return new PostgreSQLContainer(TestContainers.POSTGRESQL_DOCKER_IMAGE_NAME);
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitMqContainer() throws IOException {
        return new RabbitMQContainer(TestContainers.RABBITMQ_DOCKER_IMAGE_NAME).withAdminUser("admin")
                .withAdminPassword("admin")
                .withCopyToContainer(Transferable.of(definitionsWithShortRetryDelay()), DEFINITIONS_PATH)
                .withCopyToContainer(
                        Transferable.of(
                                "definitions.import_backend = local_filesystem\ndefinitions.local.path = " + DEFINITIONS_PATH),
                        "/etc/rabbitmq/conf.d/90-definitions.conf");
    }

    private static String definitionsWithShortRetryDelay() throws IOException {
        return Files.readString(Path.of("../../etc/docker/config/rabbitmq/definitions.json"))
                .replaceFirst("\"delayed-retry-min\": \\d+", "\"delayed-retry-min\": 100");
    }

}
