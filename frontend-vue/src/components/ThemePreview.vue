<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

<template>
  <div class="theme-preview">
    <pre class="theme-preview-code" :style="{ background: base.background, color: base.foreground }"><template v-for="(segment, index) in segments" :key="index"><span :style="segment.style">{{ segment.text }}</span></template></pre>
  </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { tokenize, type TokenizerKey } from '../editor/tokenize'
import { styleForScope, type EditorTheme } from '../editor/theme'

const props = withDefaults(defineProps<{ theme: EditorTheme | null; language?: TokenizerKey }>(), { language: 'rfl' })
type Sample = { label: string; code: string }
const samples: Record<TokenizerKey, Sample> = {
  rfl: { label: 'RFL', code: `import radar.core.http.get@1.0.0\nFeature: billing-service REST service\n  Verify that the billing-service REST service answers hello world.\n\nAliases:\n  rest: 'http://billing-service-rest'\n\nScenario: REST service answers hello world\n  Given Send HTTP GET request to '$rest/hello'\n  Then HTTP response status equals '200'\n  Then Response body has field 'message' equal to 'hello world'` },
  json: { label: 'JSON', code: `{\n  "name": "billing-service",\n  "port": 8000,\n  "enabled": true,\n  "tags": ["rest", "api"]\n}` },
  yaml: { label: 'YAML', code: `name: billing-service\nport: 8000\nenabled: true\nlabels:\n  team: platform\n  tier: backend` },
  python: { label: 'Python', code: `import json\n\ndef handler(request: dict) -> dict:\n    # answer the health probe\n    return {"status": "ok", "port": 8000}\n` },
  plain: { label: 'TXT', code: `Radar control room\n\nPlain text has no syntax tokens.\nTheme base colors still apply.` },
  javascript: { label: 'JavaScript', code: `const port = 8000;\nfunction answer(request) {\n  // return a small JSON payload\n  return { status: 'ok', port };\n}` },
  typescript: { label: 'TypeScript', code: `interface Answer { status: string; port: number }\n\nconst answer: Answer = { status: 'ok', port: 8000 };` },
  java: { label: 'Java', code: `public class Answer {\n    private final String status = "ok";\n    private final int port = 8000;\n}` },
  kotlin: { label: 'Kotlin', code: `data class Answer(val status: String, val port: Int)\n\nfun answer(): Answer = Answer("ok", 8000)` },
  groovy: { label: 'Groovy', code: `class Answer {\n  String status = 'ok'\n  int port = 8000\n}` },
  csharp: { label: 'C#', code: `public record Answer(string Status, int Port);\n\nvar answer = new Answer("ok", 8000);` },
  cpp: { label: 'C / C++', code: `struct Answer {\n    const char* status = "ok";\n    int port = 8000;\n};` },
  go: { label: 'Go', code: `type Answer struct {\n    Status string\n    Port int\n}\n\nanswer := Answer{Status: "ok", Port: 8000}` },
  rust: { label: 'Rust', code: `struct Answer {\n    status: String,\n    port: u16,\n}\n\nlet answer = Answer { status: "ok".into(), port: 8000 };` },
  ruby: { label: 'Ruby', code: `class Answer\n  attr_reader :status, :port\n  def initialize\n    @status = 'ok'\n    @port = 8000\n  end\nend` },
  php: { label: 'PHP', code: `<?php\nclass Answer {\n    public string $status = 'ok';\n    public int $port = 8000;\n}` },
  sql: { label: 'SQL', code: `SELECT name, port\nFROM services\nWHERE enabled = true\n  AND port >= 8000\nORDER BY name;` },
  graphql: { label: 'GraphQL', code: `query Service {\n  service(name: "billing-service") {\n    name\n    port\n    enabled\n  }\n}` },
  xml: { label: 'XML', code: `<?xml version="1.0"?>\n<service name="billing-service" port="8000">\n  <status>ok</status>\n</service>` },
  html: { label: 'HTML', code: `<!doctype html>\n<html lang="en">\n  <body class="page">\n    <h1>Radar</h1>\n  </body>\n</html>` },
  css: { label: 'CSS', code: `.status {\n  color: #7fd49a;\n  padding: 8px 12px;\n  border-radius: 6px;\n}` },
  scss: { label: 'SCSS', code: `$accent: #7fd49a;\n\n.status {\n  color: $accent;\n  &:hover { color: white; }\n}` },
  markdown: { label: 'Markdown', code: `# Radar\n\nA **feature** describes a test scenario.\n\n- feature\n- plan\n- ecosystem\n\n\`\`\`\nradar plan run billing-service\n\`\`\`` },
  shell: { label: 'Shell', code: `#!/usr/bin/env bash\nset -euo pipefail\n\nNAME="billing-service"\necho "starting $NAME"\n./start-cli.sh plan run "$NAME"` },
  dockerfile: { label: 'Dockerfile', code: `FROM eclipse-temurin:21-jre\nWORKDIR /app\nCOPY build/libs/app.jar app.jar\nEXPOSE 8080\nENTRYPOINT ["java", "-jar", "app.jar"]` },
  toml: { label: 'TOML', code: `[service]\nname = "billing-service"\nport = 8000\nenabled = true` },
  ini: { label: 'INI', code: `[service]\nname = billing-service\nport = 8000\nenabled = true` },
  properties: { label: 'Properties', code: `service.name=billing-service\nservice.port=8000\nservice.enabled=true` },
  csv: { label: 'CSV', code: `name,port,enabled\nbilling-service,8000,true\ngraphql-router,24000,true` },
  tsv: { label: 'TSV', code: `name\tport\tenabled\nbilling-service\t8000\ttrue\ngraphql-router\t24000\ttrue` },
  protobuf: { label: 'Protocol Buffers', code: `syntax = "proto3";

message Service {
  string name = 1;
  int32 port = 2;
}` },
  avro: { label: 'Avro schema', code: `{
  "type": "record",
  "name": "Service",
  "fields": [
    { "name": "name", "type": "string" }
  ]
}` },
  thrift: { label: 'Thrift', code: `struct Service {
  1: required string name,
  2: optional i32 port
}` },
  json5: { label: 'JSON5', code: `{
  // comments are allowed
  name: 'billing-service',
  port: 8000,
}` },
  jsonc: { label: 'JSONC', code: `{
  /* JSON with comments */
  "name": "billing-service",
  "port": 8000
}` },
  jsonl: { label: 'JSON Lines', code: `{"name":"billing-service","port":8000}
{"name":"graphql-router","port":24000}` },
  har: { label: 'HTTP Archive', code: `{
  "log": {
    "version": "1.2",
    "entries": []
  }
}` },
  xquery: { label: 'XQuery', code: `for $service in doc("services.xml")//service
return <name>{ $service/@name }</name>` },
  xslt: { label: 'XSLT', code: `<xsl:stylesheet version="1.0">
  <xsl:template match="/">
    <services><xsl:apply-templates/></services>
  </xsl:template>
</xsl:stylesheet>` },
  xsd: { label: 'XML Schema', code: `<xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema">
  <xs:element name="service" type="xs:string"/>
</xs:schema>` }
}
const sampleKey = computed(() => props.language)
const base = computed(() => ({ ...{ background: '#101820', foreground: '#dbe7f7' }, ...(props.theme?.definition?.base || {}) }))
const segments = computed(() => {
  const sample = samples[sampleKey.value] || samples.plain
  if (sampleKey.value === 'plain' || sampleKey.value === 'csv' || sampleKey.value === 'tsv') return [{ text: sample.code, style: {} }]
  const tokens = tokenize(sample.code, sampleKey.value)
  const result: Array<{ text: string; style: Record<string, string> }> = []
  let cursor = 0
  for (const token of tokens) {
    if (token.from > cursor) result.push({ text: sample.code.slice(cursor, token.from), style: {} })
    const rule = styleForScope(props.theme, token.scope)
    const style: Record<string, string> = {}
    if (rule?.foreground) style.color = rule.foreground
    if (rule?.background) style.background = rule.background
    if (rule?.fontStyle?.includes('italic')) style.fontStyle = 'italic'
    if (rule?.fontStyle?.includes('bold')) style.fontWeight = '700'
    if (rule?.fontStyle?.includes('underline')) style.textDecoration = 'underline'
    result.push({ text: sample.code.slice(token.from, token.to), style })
    cursor = token.to
  }
  if (cursor < sample.code.length) result.push({ text: sample.code.slice(cursor), style: {} })
  return result
})
</script>
<style scoped>
.theme-preview { margin-top: 14px; border: 1px solid var(--line-soft); border-radius: 9px; overflow: hidden; }
.theme-preview-code { margin: 0; padding: 14px 16px; min-height: 250px; overflow: auto; font-family: var(--mono); font-size: 11px; line-height: 1.7; white-space: pre-wrap; }
</style>
