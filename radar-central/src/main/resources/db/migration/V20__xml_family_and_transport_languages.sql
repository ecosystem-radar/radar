-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
--
-- Licensed under the Apache License, Version 2.0 (the "License");
-- you may not use this file except in compliance with the License.
-- You may obtain a copy of the License at
--
--     http://www.apache.org/licenses/LICENSE-2.0
--
-- Unless required by applicable law or agreed to in writing, software
-- distributed under the License is distributed on an "AS IS" BASIS,
-- WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
-- See the License for the specific language governing permissions and
-- limitations under the License.

UPDATE editor_language
SET extensions = '.xml,.svg,.xhtml,.rss,.atom,.wsdl,.wadl,.fo,.rdf,.owl,.xsl,.xslt,.xsd,.xq,.xquery'
WHERE id = 'xml';

INSERT INTO editor_language (id, name, extensions, tokenizer_key, builtin) VALUES
    ('protobuf', 'Protocol Buffers', '.proto', 'protobuf', TRUE),
    ('avro', 'Avro schema', '.avsc', 'avro', TRUE),
    ('thrift', 'Thrift', '.thrift', 'thrift', TRUE),
    ('json5', 'JSON5', '.json5', 'json5', TRUE),
    ('jsonc', 'JSON with comments', '.jsonc', 'jsonc', TRUE),
    ('jsonl', 'JSON Lines', '.jsonl,.ndjson', 'jsonl', TRUE),
    ('har', 'HTTP Archive', '.har', 'har', TRUE),
    ('xquery', 'XQuery', '.xq,.xquery', 'xquery', TRUE),
    ('xslt', 'XSLT', '.xsl,.xslt', 'xslt', TRUE),
    ('xsd', 'XML Schema', '.xsd', 'xsd', TRUE);
