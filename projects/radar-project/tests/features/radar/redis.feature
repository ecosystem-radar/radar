
import radar.core.redis.delete@1.0.0
import radar.core.redis.exists@1.0.0
import radar.core.redis.get-equals-from-file@1.0.0
import radar.core.redis.get-equals@1.0.0
import radar.core.redis.increment@1.0.0
import radar.core.redis.missing@1.0.0
import radar.core.redis.set-from-file@1.0.0
import radar.core.redis.set@1.0.0
import radar.core.redis.wait-for-key@1.0.0
import radar.core.redis.wait-for-value@1.0.0

Feature: Radar self-testing redis
  Verify the redis unit prefill and the redis steps against the self-testing ground.

  Aliases:
    txt: 'radar/redis/redis-txt-connection.yaml'
    json: 'radar/redis/redis-json-connection.yaml'
    user-txt: 'radar/redis/user.txt'
    user-json: 'radar/redis/user.json'

  Scenario: Prefilled from text and json
    Then Redis key 'user:1' equals 'Jessica' in '$txt'
    And Redis key 'greeting' equals 'hello world' in '$txt'
    And Redis key 'user:2' equals 'Bob' in '$json'
    And Redis key 'json:greeting' equals 'hello json' in '$json'

  Scenario: Set and update a value from text
    Given Set Redis key 'lab:key' to 'first' in '$txt'
    Then Redis key 'lab:key' equals 'first' in '$txt'
    Given Set Redis key 'lab:key' to 'second' in '$txt'
    Then Redis key 'lab:key' equals 'second' in '$txt'

  Scenario: Set a value from a text file
    Given Set Redis key 'lab:file-txt' from file '$user-txt' in '$txt'
    Then Redis key 'lab:file-txt' equals file '$user-txt' in '$txt'

  Scenario: Set a value from a json file
    Given Set Redis key 'lab:file-json' from file '$user-json' in '$json'
    Then Redis key 'lab:file-json' equals file '$user-json' in '$json'

  Scenario: Delete a key
    Given Set Redis key 'lab:delete' to 'x' in '$txt'
    Then Redis key 'lab:delete' exists in '$txt'
    Given Delete Redis key 'lab:delete' in '$txt'
    Then Redis key 'lab:delete' is missing in '$txt'

  Scenario: Increment a counter
    Given Set Redis key 'lab:counter' to '1' in '$txt'
    Given Increment Redis key 'lab:counter' by 2 in '$txt'
    Then Redis key 'lab:counter' equals '3' in '$txt'

  Scenario: Wait for a value
    Given Set Redis key 'lab:wait' to 'ready' in '$json'
    Then Wait up to 5 seconds for Redis key 'lab:wait' to equal 'ready' in '$json'
    And Wait up to 5 seconds for Redis key 'lab:wait' in '$json'
