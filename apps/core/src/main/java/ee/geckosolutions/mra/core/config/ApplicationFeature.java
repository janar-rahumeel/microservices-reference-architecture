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
package ee.geckosolutions.mra.core.config;

import org.togglz.core.Feature;
import org.togglz.core.annotation.Label;

/**
 * Feature flags owned by this service and registered with the feature server. Names must be unique across all services, as the
 * feature server rejects a name already registered by another service.
 */
public enum ApplicationFeature implements Feature {

    @Label("Customer deletion")
    CUSTOMER_DELETION

}
