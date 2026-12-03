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

Feature: General JSON and XML assertions
  Verify the general assertion steps against fixture bodies.

  Scenario: Assert a JSON fixture
    Given Load body from resource 'radar/assertions/user.json'
    Then Response body equals resource 'radar/assertions/user.json'
    Then Response body has field 'name' equal to 'Ada'
    Then Response body has field 'age' equal to number 37
    Then Response body has field 'name' not empty

  Scenario: Assert an XML fixture
    Given Load body from resource 'radar/assertions/user.xml'
    Then Response body XML equals resource 'radar/assertions/user.xml'
    Then Response body XML has path '/user/name' equal to 'Ada'
    Then Response body XML has path '/user/name' not empty
