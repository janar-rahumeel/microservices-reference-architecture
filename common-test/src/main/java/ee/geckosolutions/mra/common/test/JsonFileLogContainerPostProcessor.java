/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.test;

import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.LogConfig;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.testcontainers.containers.GenericContainer;

public class JsonFileLogContainerPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        if (bean instanceof GenericContainer<?> genericContainer) {
            genericContainer.withCreateContainerCmdModifier(createContainerCmd -> {
                HostConfig hostConfig = createContainerCmd.getHostConfig();
                if (hostConfig != null) {
                    hostConfig.withLogConfig(new LogConfig(LogConfig.LoggingType.JSON_FILE));
                }
            });
        }
        return bean;
    }

}
