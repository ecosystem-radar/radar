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

import radar.core.graphql.mutation@1.0.0
import radar.core.graphql.query-poll@1.0.0
import radar.core.graphql.query@1.0.0
import radar.core.graphql.response-no-errors@1.0.0
import radar.core.json.path-equals-number@1.0.0
import radar.core.json.path-equals-request-field@1.0.0
import radar.core.json.path-equals@1.0.0
import radar.core.json.path-not-empty@1.0.0

Feature: GraphQL server and router
  Verify GraphQL queries and mutations through the self-testing router.

  Scenario: Query fields through the router
    Given Call graphql query with parameters
          'radar/graphql/get-user/variables.json'
          and query 'radar/graphql/get-user/query.graphql'
    Then GraphQL response has no errors
    Then Response body has field 'data.user.name' not empty
    Then Response body has field 'data.user.name' equal to 'Jessica'
    Then Response body has field 'data.user.age' equal to number 37
    Then Response body has field 'data.user.id' equal to request field 'id'

  Scenario: Mutation through the router
    Given Call graphql mutation with parameters
          'radar/graphql/create-user/variables.json'
          and query 'radar/graphql/create-user/query.graphql'
    Then GraphQL response has no errors
    Then Response body has field 'data.createUser.name' equal to 'Jessica'
    Then Response body has field 'data.createUser.age' equal to number 42

  Scenario: Poll query through the router
    Given Poll graphql query with parameters 'radar/graphql/hello/variables.json'
          and query 'radar/graphql/hello/query.graphql' until result is not empty
    Then GraphQL response has no errors
    Then Response body has field 'data.hello' equal to 'hello from graphql-server'
