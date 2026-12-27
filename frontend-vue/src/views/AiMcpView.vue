<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content mcp-page">
    <section class="hero mcp-hero">
      <div class="hero-copy">
        <div class="eyebrow accent">AI / MCP</div>
        <h1 class="title-with-icon"><AppIcon name="ai" :size="34" /><span>MCP Radar</span></h1>
        <p>Connect your AI harness to Radar. The harness brings its own model and uses Radar MCP to create local projects, write ecosystems and E2E tests, and run them. No Radar AI token or user session is needed.</p>
      </div>
      <div class="hero-actions"><span class="soft-pill">Local · no auth</span></div>
    </section>

    <section class="panel mcp-endpoint-panel">
      <div class="mcp-panel-head"><div><div class="eyebrow">ENDPOINT</div><h2>Streamable HTTP MCP</h2></div></div>
      <div class="mcp-endpoint-row">
        <code>{{ endpoint }}</code>
        <button class="btn btn-ghost" type="button" @click="copy(endpoint)">{{ copied === endpoint ? 'Copied' : 'Copy' }}</button>
      </div>
      <p class="mcp-note">No headers, API key or account token. The server is available only on this machine while Radar is running.</p>
    </section>

    <section class="panel mcp-harness-panel">
      <div class="panel-head">
        <div><div class="eyebrow">SETUP</div><h2>Connect your AI harness</h2></div>
        <span class="soft-pill">choose one</span>
      </div>
      <div class="mcp-harness-tabs" role="tablist" aria-label="AI harness">
        <button v-for="harness in harnesses" :key="harness.id" class="mcp-harness-tab" :class="{ active: selectedId === harness.id }" type="button" role="tab" :aria-selected="selectedId === harness.id" @click="selectedId = harness.id">{{ harness.name }}</button>
      </div>
      <div class="mcp-harness-body">
        <div class="mcp-harness-copy">
          <h3>{{ selectedHarness.name }}</h3>
          <p>{{ selectedHarness.summary }}</p>
          <ol>
            <li v-for="step in selectedHarness.steps" :key="step">{{ step }}</li>
          </ol>
        </div>
        <div class="mcp-config-card">
          <div class="mcp-config-head"><span class="eyebrow">{{ selectedHarness.configLabel }}</span><button class="btn btn-ghost mcp-copy-button" type="button" @click="copy(selectedHarness.code)">{{ copied === selectedHarness.code ? 'Copied' : 'Copy' }}</button></div>
          <pre><code>{{ selectedHarness.code }}</code></pre>
        </div>
      </div>
    </section>

    <section class="panel mcp-tools-panel">
      <div class="mcp-panel-head"><div><div class="eyebrow">TOOLS</div><h2>What the harness can do</h2></div></div>
      <div class="mcp-tool-groups">
        <div v-for="group in toolGroups" :key="group.label" class="mcp-tool-group">
          <strong>{{ group.label }}</strong>
          <div class="mcp-tool-list"><code v-for="tool in group.tools" :key="tool">{{ tool }}</code></div>
        </div>
      </div>
    </section>

    <section class="panel mcp-example-panel">
      <div class="mcp-panel-head"><div><div class="eyebrow">TRY IT</div><h2>Ask your harness</h2></div></div>
      <pre class="mcp-prompt"><code>{{ examplePrompt }}</code></pre>
      <p class="mcp-note">The harness can create a local project, inspect the unit and step catalogs, write the ecosystem and test files, and start a plan run. Poll the run until it finishes, then fix and rerun on failures.</p>
    </section>

    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>AI</span><span class="footer-sep">·</span><span>MCP Radar</span><span class="footer-spacer"></span><span class="mono">local tools</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
interface Harness {
  id: string
  name: string
  summary: string
  configLabel: string
  steps: string[]
  code: string
}
const endpoint = computed(() => `${window.location.protocol}//${window.location.hostname}:8097/mcp`)
const selectedId = ref('claude-code')
const copied = ref('')
let copyTimer: number | undefined
const toolGroups = [
  { label: 'Projects', tools: ['radar_list_projects', 'radar_get_project', 'radar_create_project', 'radar_update_project', 'radar_delete_project'] },
  { label: 'Catalogs', tools: ['radar_list_units', 'radar_read_unit', 'radar_list_steps', 'radar_read_step'] },
  { label: 'Ecosystems', tools: ['radar_list_ecosystems', 'radar_read_ecosystem', 'radar_save_ecosystem'] },
  { label: 'Features', tools: ['radar_list_features', 'radar_read_feature', 'radar_save_feature'] },
  { label: 'Plans', tools: ['radar_list_plans', 'radar_read_plan', 'radar_save_plan'] },
  { label: 'Resources', tools: ['radar_list_resources', 'radar_read_resource', 'radar_save_resource'] },
  { label: 'Runs', tools: ['radar_run_plan', 'radar_list_runs', 'radar_get_run', 'radar_stop_run'] },
]
const harnesses = computed<Harness[]>(() => [
  {
    id: 'claude-code',
    name: 'Claude Code',
    summary: 'Add Radar as a streamable HTTP MCP server from the Claude Code CLI.',
    configLabel: 'Terminal',
    steps: ['Run this command in a terminal.', 'Open Claude Code, run /mcp, and confirm that radar is connected.', 'Ask Claude Code to use the Radar tools.'],
    code: `claude mcp add --transport http radar ${endpoint.value}`,
  },
  {
    id: 'cursor',
    name: 'Cursor',
    summary: 'Add Radar to the Cursor MCP configuration, project-wide or globally.',
    configLabel: '~/.cursor/mcp.json',
    steps: ['Add the radar entry to ~/.cursor/mcp.json or .cursor/mcp.json.', 'Reload the MCP servers in Cursor.', 'Ask Cursor to use the radar tools.'],
    code: `{
  "mcpServers": {
    "radar": {
      "url": "${endpoint.value}"
    }
  }
}`,
  },
  {
    id: 'codex',
    name: 'Codex',
    summary: 'Register Radar in the Codex CLI configuration.',
    configLabel: '~/.codex/config.toml',
    steps: ['Add the mcp_servers.radar section to ~/.codex/config.toml.', 'Restart the Codex CLI session.', 'Ask Codex to use the radar tools.'],
    code: `[mcp_servers.radar]
url = "${endpoint.value}"`,
  },
  {
    id: 'vscode',
    name: 'VS Code',
    summary: 'Add Radar to a VS Code workspace MCP configuration.',
    configLabel: '.vscode/mcp.json',
    steps: ['Create or edit .vscode/mcp.json in your project.', 'Start the radar MCP server from the VS Code MCP panel.', 'Ask the coding agent to use the radar tools.'],
    code: `{
  "servers": {
    "radar": {
      "type": "http",
      "url": "${endpoint.value}"
    }
  }
}`,
  },
  {
    id: 'claude-desktop',
    name: 'Claude Desktop',
    summary: 'Bridge the local HTTP endpoint into Claude Desktop with mcp-remote.',
    configLabel: 'claude_desktop_config.json',
    steps: ['Requires Node.js and npx on your machine.', 'Add the configuration to ~/Library/Application Support/Claude/claude_desktop_config.json on macOS (or the equivalent Windows path).', 'Restart Claude Desktop and confirm that radar is listed.'],
    code: `{
  "mcpServers": {
    "radar": {
      "command": "npx",
      "args": ["-y", "mcp-remote", "${endpoint.value}"]
    }
  }
}`,
  },
  {
    id: 'generic',
    name: 'Other MCP client',
    summary: 'Any client that supports streamable HTTP MCP can connect directly.',
    configLabel: 'MCP endpoint',
    steps: ['Add a streamable HTTP MCP server with the URL below.', 'Do not configure an authorization header: local MCP Radar has no auth.', 'Select the radar tools in the harness.'],
    code: endpoint.value,
  },
])
const selectedHarness = computed(() => harnesses.value.find((harness) => harness.id === selectedId.value) || harnesses.value[0])
const examplePrompt = 'Use Radar MCP. Create a local project named checkout-demo, design a simple HTTP ecosystem, add a feature and plan that prove the endpoint works, and run the plan. Inspect the result and fix any failures.'
async function copy(value: string) {
  try {
    await navigator.clipboard.writeText(value)
    copied.value = value
    if (copyTimer) window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => { copied.value = '' }, 1800)
  } catch { /* clipboard unavailable */ }
}
onBeforeUnmount(() => { if (copyTimer) window.clearTimeout(copyTimer) })
</script>
<style scoped>
.mcp-page { max-width: 1220px; }
.mcp-hero { padding-bottom: 22px; }
.mcp-panel-head { padding: 17px 19px 14px; border-bottom: 1px solid var(--line-soft); }
.mcp-panel-head h2 { margin: 5px 0 0; color: #eef4ff; font-size: 15px; font-weight: 600; letter-spacing: -0.02em; }
.mcp-endpoint-panel, .mcp-tools-panel, .mcp-example-panel { padding-bottom: 16px; }
.mcp-endpoint-panel, .mcp-harness-panel, .mcp-tools-panel { margin-bottom: 16px; }
.mcp-endpoint-row { display: flex; align-items: center; gap: 10px; margin: 16px 19px 10px; }
.mcp-endpoint-row code { flex: 1; min-width: 0; padding: 10px 11px; border: 1px solid var(--line); border-radius: 7px; color: var(--text-2); background: var(--panel-2); font-family: var(--mono); font-size: 9px; white-space: nowrap; overflow-x: auto; }
.mcp-endpoint-row .btn { height: 34px; }
.mcp-note { margin: 0 19px; color: var(--muted); font-size: 10px; line-height: 1.6; }
.mcp-tool-groups { display: grid; gap: 10px; padding: 15px 19px 0; }
.mcp-tool-group { display: grid; grid-template-columns: 90px minmax(0, 1fr); align-items: baseline; gap: 10px; }
.mcp-tool-group strong { color: var(--text-2); font-family: var(--mono); font-size: 9px; font-weight: 500; }
.mcp-tool-list { display: flex; flex-wrap: wrap; gap: 5px; }
.mcp-tool-list code { padding: 3px 5px; border: 1px solid var(--line-soft); border-radius: 4px; color: var(--muted); background: rgba(255, 255, 255, .018); font-family: var(--mono); font-size: 8px; }
.mcp-harness-tabs { display: flex; flex-wrap: wrap; gap: 4px; padding: 12px 18px 0; border-bottom: 1px solid var(--line-soft); }
.mcp-harness-tab { padding: 8px 11px; border: 1px solid transparent; border-bottom: 0; border-radius: 6px 6px 0 0; color: var(--muted); background: transparent; font-family: var(--mono); font-size: 9px; cursor: pointer; }
.mcp-harness-tab:hover { color: var(--text-2); }
.mcp-harness-tab.active { color: #dceaff; border-color: var(--line); background: var(--panel-2); }
.mcp-harness-body { display: grid; grid-template-columns: minmax(0, .8fr) minmax(0, 1.2fr); gap: 22px; padding: 19px; }
.mcp-harness-copy h3 { margin: 0; color: #eef4ff; font-size: 17px; letter-spacing: -0.02em; }
.mcp-harness-copy p { margin: 8px 0 0; color: var(--muted); font-size: 11px; line-height: 1.6; }
.mcp-harness-copy ol { margin: 14px 0 0; padding-left: 18px; color: var(--text-2); font-size: 10px; line-height: 1.65; }
.mcp-harness-copy li + li { margin-top: 6px; }
.mcp-config-card { min-width: 0; border: 1px solid var(--line); border-radius: 9px; background: #0a141f; overflow: hidden; }
.mcp-config-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; min-height: 37px; padding: 0 10px 0 13px; border-bottom: 1px solid var(--line-soft); }
.mcp-copy-button { height: 26px; padding: 0 8px; font-size: 8px; }
.mcp-config-card pre, .mcp-prompt { margin: 0; padding: 15px 16px; overflow: auto; color: var(--text-2); font-family: var(--mono); font-size: 10px; line-height: 1.65; white-space: pre-wrap; overflow-wrap: anywhere; }
.mcp-example-panel .mcp-prompt { border-bottom: 1px solid var(--line-soft); }
.mcp-example-panel .mcp-note { margin: 14px 19px 0; }
@media (max-width: 900px) { .mcp-harness-body { grid-template-columns: 1fr; } }
@media (max-width: 640px) { .mcp-tool-group { grid-template-columns: 1fr; gap: 4px; } .mcp-endpoint-row { align-items: stretch; flex-direction: column; } }
</style>
