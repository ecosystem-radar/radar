import radar.core.mongodb.insert@1.0.0
import radar.core.mongodb.count@1.0.0
import radar.core.mongodb.exists@1.0.0
import radar.core.mongodb.not-exists@1.0.0
import radar.core.mongodb.field-equals@1.0.0
import radar.core.mongodb.update@1.0.0
import radar.core.mongodb.delete@1.0.0
import radar.core.mongodb.clear@1.0.0
import radar.core.mongodb.wait-for-document@1.0.0

Feature: Radar self-testing mongodb
  Verify the MongoDB unit and the MongoDB steps against the self-testing ground.

  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/customer.json'
    update: 'radar/mongodb/update.json'

  Scenario: Insert and query a document
    Given Clear MongoDB collection 'billing' in '$db'
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Then MongoDB collection 'billing' has 1 documents matching '{"customer":"Jessica"}' in '$db'
    And MongoDB collection 'billing' has a document matching '{"customer":"Jessica"}' in '$db'
    And MongoDB document in 'billing' matching '{"customer":"Jessica"}' has field 'amount' equal to '42' in '$db'

  Scenario: Update and delete a document
    Given Clear MongoDB collection 'billing' in '$db'
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Given Update MongoDB documents in 'billing' matching '{"customer":"Jessica"}' with '$update' in '$db'
    Then MongoDB document in 'billing' matching '{"customer":"Jessica"}' has field 'amount' equal to '99' in '$db'
    And MongoDB document in 'billing' matching '{"customer":"Jessica"}' has field 'active' equal to 'false' in '$db'
    Given Delete MongoDB documents from 'billing' matching '{"customer":"Jessica"}' in '$db'
    Then MongoDB collection 'billing' has no document matching '{"customer":"Jessica"}' in '$db'
    And MongoDB collection 'billing' has 0 documents matching '{}' in '$db'

  Scenario: Wait for a document
    Given Clear MongoDB collection 'billing' in '$db'
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Then Wait up to 5 seconds for MongoDB document in 'billing' matching '{"customer":"Jessica"}' in '$db'
