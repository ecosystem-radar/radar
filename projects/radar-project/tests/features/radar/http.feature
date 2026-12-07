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

import radar.core.http.delete@1.0.0
import radar.core.http.get@1.0.0
import radar.core.http.post@1.0.0
import radar.core.http.put@1.0.0
import radar.core.http.request-header@1.0.0
import radar.core.http.response-header@1.0.0
import radar.core.http.status@1.0.0
import radar.core.json.path-equals@1.0.0

Feature: HTTP REST server
  Verify HTTP methods against the self-testing REST server.

  Aliases:
    http: 'http://radar-http-server'

  Scenario: GET with query parameters and headers
    Given Set HTTP request header "X-Test" to "abc"
    And Send HTTP GET request to '$http/users'
        with parameters 'radar/http/get-user/parameters.json'
    Then HTTP response status equals '200'
    Then Response body has field 'name' equal to 'Jessica'
    Then HTTP response header "X-Answer" equals "ok"

  Scenario: POST with a JSON body
    Given Send HTTP POST request to '$http/users' with body 'radar/http/create-user/body.json'
    Then HTTP response status equals '201'
    Then Response body has field 'name' equal to 'Jessica'

  Scenario: PUT with a JSON body
    Given Send HTTP PUT request to '$http/users/1' with body 'radar/http/update-user/body.json'
    Then HTTP response status equals '200'
    Then Response body has field 'name' equal to 'Jessica SecondName'

  Scenario: DELETE with query parameters
    Given Send HTTP DELETE request to '$http/users/1'
          with parameters 'radar/http/delete-user/parameters.json'
    Then HTTP response status equals '204'
