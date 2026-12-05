# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import radar.core.chromium.contains-text@1.0.0
import radar.core.chromium.open@1.0.0
import radar.core.chromium.title@1.0.0

Feature: Chromium HTML page
  Verify that headless Chromium renders the page served by the HTTP page server.

  Scenario: Rendered page contains expected content
    When Open page 'http://radar-page-server/' in Chromium browser 'http://browser:9222'
    Then Page HTML contains 'Radar Chromium'
    And Page title equals 'Radar Chromium'
