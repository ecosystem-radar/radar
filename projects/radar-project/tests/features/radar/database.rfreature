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

import radar.core.json.equals-resource@1.0.0
import radar.core.json.response-body-has-items@1.0.0
import radar.core.json.response-body-items-equal-resource-any-order@1.0.0
import radar.core.sqldatabase.clean@1.0.0
import radar.core.sqldatabase.find-like@1.0.0
import radar.core.sqldatabase.insert@1.0.0
import radar.core.sqldatabase.query@1.0.0
import radar.core.sqldatabase.read@1.0.0

Feature: Radar self-testing database
  Verify radar database test steps against the self-testing ground.

  Aliases:
    db: 'radar/db/radar-db-connection.yaml'
    insert-row: 'radar/db/insert_and_read/self_testing.json'
    like-row: 'radar/db/find_like/like_row.json'
    count-json: 'radar/db/query_count/query_count.json'
    count-sql: 'radar/db/query_count/query_count.sql'
    any-json: 'radar/db/query_any_order/query_any_order.json'
    any-sql: 'radar/db/query_any_order/query_any_order.sql'
    ordered-json: 'radar/db/query_ordered/query_ordered.json'
    ordered-sql: 'radar/db/query_ordered/query_ordered.sql'

  Before every feature:
    Given Clean all sql tables in database '$db'

  Scenario: Insert and read a database row
    Given Insert into sql database '$db' table 'self_testing' from resource '$insert-row'
    Then Find any sql row in database '$db' table 'self_testing' with field 'name' equals 'radar'

  Scenario: Find rows with LIKE
    Given Insert into sql database '$db' table 'self_testing' from resource '$like-row'
    Then Find any sql row in database '$db' table 'self_testing' with field 'name' like '%radar-like%'

  Scenario: SQL query row count
    Given Insert into sql database '$db' table 'self_testing' from resource '$count-json'
    And Make SQL query in database '$db' table 'self_testing' from file '$count-sql'
    Then Response body has '1' items

  Scenario: SQL query rows match JSON in any order
    Given Insert into sql database '$db' table 'self_testing' from resource '$any-json'
    And Make SQL query in database '$db' table 'self_testing' from file '$any-sql'
    Then Response body has items equal resource '$any-json' in any order

  Scenario: SQL query rows match JSON in order
    Given Insert into sql database '$db' table 'self_testing' from resource '$ordered-json'
    And Make SQL query in database '$db' table 'self_testing' from file '$ordered-sql'
    Then Response body equals resource '$ordered-json'
