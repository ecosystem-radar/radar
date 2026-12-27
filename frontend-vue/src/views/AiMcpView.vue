<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content mcp-page">
    <section class="mcp-hero">
      <div class="mcp-hero-copy">
        <div class="mcp-kicker"><span class="mcp-kicker-dot"></span> AI / MCP Radar</div>
        <h1>Connect Radar<br><span>to your AI.</span></h1>
        <p>Connect Claude Code, Cursor, Codex, DeepSeek Harness or any streamable HTTP MCP client. Your model stays in your harness; Radar gives it typed tools to create local projects, design ecosystems, wire in service images, write E2E tests, and run them.</p>
        <div class="mcp-hero-actions">
          <button class="btn btn-primary mcp-primary" type="button" @click="copy(endpoint)"><AppIcon name="mcp" :size="14" /><span>{{ copied === endpoint ? 'Endpoint copied' : 'Copy MCP endpoint' }}</span></button>
          <a class="btn btn-ghost mcp-secondary" href="#harnesses"><AppIcon name="arrow-down" :size="14" /><span>Connect</span></a>
        </div>
        <div class="mcp-hero-meta"><span><b>27</b> typed tools</span><i></i><span>Local only</span><i></i><span>No LLM token</span></div>
        <div class="mcp-hero-compatible"><span>Works with</span><HarnessIcon v-for="name in heroHarnesses" :key="name" :name="name" :size="26" /></div>
      </div>
      <div class="mcp-hero-window">
        <div class="mcp-window-bar"><span class="mcp-window-dots"><i></i><i></i><i></i></span><code>mcp.json</code><span class="mcp-window-status"><i></i> local</span></div>
        <pre><code>{
  "mcpServers": {
    "radar": {
      "url": "{{ endpoint }}"
    }
  }
}</code></pre>
        <div class="mcp-window-footer"><span class="mcp-pulse"></span><span>Radar control room</span><span class="mcp-window-arrow">→</span><span>27 tools</span></div>
      </div>
    </section>

    <section id="harnesses" class="mcp-section mcp-connect">
      <div class="mcp-section-head">
        <div><div class="eyebrow accent">HARNESS</div><h2>Bring your own AI.</h2></div>
        <p>Pick a client, copy its configuration and start a session. The tools appear with the <code>radar</code> prefix; no Radar login or LLM token is involved.</p>
      </div>
      <div class="mcp-harness-layout">
        <aside class="mcp-harness-list" role="tablist" aria-label="AI harness">
          <button v-for="harness in harnesses" :key="harness.id" class="mcp-harness-option" :class="{ active: selectedId === harness.id }" type="button" role="tab" :aria-selected="selectedId === harness.id" @click="selectedId = harness.id">
            <HarnessIcon :name="harness.id" :size="38" />
            <span class="mcp-harness-option-copy"><strong>{{ harness.name }}</strong><small>{{ harness.tagline }}</small></span>
            <AppIcon name="chevron" :size="13" class="mcp-harness-option-arrow" />
          </button>
        </aside>
        <div class="mcp-harness-detail">
          <div class="mcp-harness-head">
            <HarnessIcon :name="selectedHarness.id" :size="54" />
            <div><div class="eyebrow accent">CONNECT WITH</div><h2>{{ selectedHarness.name }}</h2><p>{{ selectedHarness.summary }}</p></div>
          </div>
          <ol class="mcp-steps"><li v-for="step in selectedHarness.steps" :key="step">{{ step }}</li></ol>
          <div class="mcp-editor">
            <div class="mcp-editor-head">
              <span class="mcp-editor-dots"><i></i><i></i><i></i></span>
              <div class="mcp-editor-tabs"><button v-for="(file, index) in selectedHarness.files" :key="file.label" class="mcp-editor-tab" :class="{ active: activeFile === index }" type="button" @click="activeFile = index">{{ file.label }}</button></div>
              <button class="mcp-editor-copy" type="button" @click="copy(currentFile.code)">{{ copied === currentFile.code ? 'Copied' : 'Copy' }}</button>
            </div>
            <pre><code>{{ currentFile.code }}</code></pre>
          </div>
        </div>
      </div>
    </section>

    <section class="mcp-section mcp-prompt-section">
      <div class="mcp-prompt-card">
        <div class="mcp-prompt-head"><div><div class="eyebrow accent">FIRST PROMPT</div><h2>Build and test a real microservice</h2></div><button class="btn btn-ghost mcp-copy-button" type="button" @click="copy(examplePrompt)">{{ copied === examplePrompt ? 'Copied' : 'Copy prompt' }}</button></div>
        <pre><code>{{ examplePrompt }}</code></pre>
      </div>
    </section>

    <section class="mcp-section mcp-tools">
      <div class="mcp-section-head">
        <div><div class="eyebrow accent">TOOLBOX</div><h2>Typed tools, not prompt tricks.</h2></div>
        <p>Every operation is explicit. Save tools write validated files; run tools start a real Radar plan and return its status.</p>
      </div>
      <div class="mcp-tool-grid">
        <article v-for="group in toolGroups" :key="group.label" class="mcp-tool-card">
          <div class="mcp-tool-card-head"><AppIcon :name="group.icon" :size="16" /><h3>{{ group.label }}</h3></div>
          <div class="mcp-tool-list"><code v-for="tool in group.tools" :key="tool">{{ tool }}</code></div>
        </article>
      </div>
    </section>

    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>AI</span><span class="footer-sep">·</span><span>MCP Radar</span><span class="footer-spacer"></span><span class="mono">local tools</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import HarnessIcon from '../components/HarnessIcon.vue'
interface HarnessFile { label: string; code: string }
interface Harness {
  id: string
  name: string
  tagline: string
  summary: string
  steps: string[]
  files: HarnessFile[]
}
const endpoint = computed(() => `${window.location.protocol}//${window.location.hostname}:8097/mcp`)
const heroHarnesses = ['claude-code', 'cursor', 'codex', 'deepseek-harness']
const selectedId = ref('claude-code')
const activeFile = ref(0)
const copied = ref('')
let copyTimer: number | undefined
watch(selectedId, () => { activeFile.value = 0; copied.value = '' })
const toolGroups = [
  { label: 'Projects', icon: 'boxes', tools: ['radar_list_projects', 'radar_get_project', 'radar_create_project', 'radar_update_project', 'radar_delete_project'] },
  { label: 'Catalogs', icon: 'cube', tools: ['radar_list_units', 'radar_read_unit', 'radar_list_steps', 'radar_read_step'] },
  { label: 'Ecosystems', icon: 'ecosystem', tools: ['radar_list_ecosystems', 'radar_read_ecosystem', 'radar_save_ecosystem'] },
  { label: 'Features', icon: 'feature', tools: ['radar_list_features', 'radar_read_feature', 'radar_save_feature'] },
  { label: 'Plans', icon: 'plan', tools: ['radar_list_plans', 'radar_read_plan', 'radar_save_plan'] },
  { label: 'Resources', icon: 'file', tools: ['radar_list_resources', 'radar_read_resource', 'radar_save_resource'] },
  { label: 'Project docs', icon: 'article', tools: ['radar_get_project_readme', 'radar_save_project_readme'] },
  { label: 'Runs', icon: 'play', tools: ['radar_run_plan', 'radar_list_runs', 'radar_get_run', 'radar_stop_run'] },
]
const harnesses = computed<Harness[]>(() => [
  {
    id: 'claude-code',
    name: 'Claude Code',
    tagline: 'CLI coding agent',
    summary: 'Register Radar as a streamable HTTP MCP server in Claude Code.',
    steps: ['Run the command below in a terminal.', 'Open Claude Code, run /mcp, and confirm that radar is connected.', 'Ask Claude Code to use the Radar tools.'],
    files: [{ label: 'Terminal', code: `claude mcp add --transport http radar ${endpoint.value}` }],
  },
  {
    id: 'cursor',
    name: 'Cursor',
    tagline: 'AI editor',
    summary: 'Add Radar to a Cursor project or global MCP configuration.',
    steps: ['Add the radar entry to ~/.cursor/mcp.json or .cursor/mcp.json.', 'Reload the MCP servers in Cursor.', 'Ask Cursor to use the Radar tools.'],
    files: [{ label: 'mcp.json', code: `{
  "mcpServers": {
    "radar": {
      "url": "${endpoint.value}"
    }
  }
}` }],
  },
  {
    id: 'codex',
    name: 'Codex',
    tagline: 'OpenAI coding agent',
    summary: 'Register Radar as a streamable HTTP server in the Codex CLI.',
    steps: ['Add the mcp_servers.radar section to ~/.codex/config.toml.', 'Restart the Codex CLI session.', 'Ask Codex to use the Radar tools.'],
    files: [{ label: 'config.toml', code: `[mcp_servers.radar]
url = "${endpoint.value}"` }],
  },
  {
    id: 'vscode',
    name: 'VS Code',
    tagline: 'Copilot Chat agent',
    summary: 'Add Radar to a VS Code workspace MCP configuration.',
    steps: ['Create or edit .vscode/mcp.json in your project.', 'Start the radar MCP server from the VS Code MCP panel.', 'Ask the coding agent to use the Radar tools.'],
    files: [{ label: 'mcp.json', code: `{
  "servers": {
    "radar": {
      "type": "http",
      "url": "${endpoint.value}"
    }
  }
}` }],
  },
  {
    id: 'claude-desktop',
    name: 'Claude Desktop',
    tagline: 'Desktop app',
    summary: 'Bridge the local HTTP endpoint into Claude Desktop with mcp-remote.',
    steps: ['Requires Node.js and npx on your machine.', 'Add the configuration to claude_desktop_config.json on macOS or Windows.', 'Restart Claude Desktop and confirm that radar is listed.'],
    files: [{ label: 'claude_desktop_config.json', code: `{
  "mcpServers": {
    "radar": {
      "command": "npx",
      "args": ["-y", "mcp-remote", "${endpoint.value}"]
    }
  }
}` }],
  },
  {
    id: 'deepseek-harness',
    name: 'DeepSeek Harness',
    tagline: 'Local bundle',
    summary: 'Install a configuration-only bundle that registers Radar in the built-in MCP client.',
    steps: ['Create a folder named radar-mcp with the two files shown here.', 'In DeepSeek Harness open Plugins → Add plugin and choose that folder.', 'Start a new session and ask it to call radar_list_projects. Tools are exposed as mcp__radar__radar_*.'],
    files: [
      { label: 'package.json', code: `{
  "name": "@local/radar-mcp",
  "version": "1.0.0",
  "private": true,
  "type": "module",
  "dsh": { "bundle": { "patch": "./cordis.patch.yml" } }
}` },
      { label: 'cordis.patch.yml', code: `- insert:
    - id: radar-mcp
      name: '@deepseek-ai/dsh-mcp-client'
      config:
        serverName: radar
        transport: streamable-http
        url: ${endpoint.value}
        failOnStartupError: true` },
    ],
  },
  {
    id: 'other',
    name: 'Other MCP client',
    tagline: 'Streamable HTTP',
    summary: 'Any client that supports streamable HTTP MCP can connect directly.',
    steps: ['Add a streamable HTTP MCP server with the URL below.', 'Do not configure an authorization header: local MCP Radar has no auth.', 'Select the radar tools in the harness.'],
    files: [{ label: 'endpoint', code: endpoint.value }],
  },
])
const selectedHarness = computed(() => harnesses.value.find((harness) => harness.id === selectedId.value) || harnesses.value[0])
const currentFile = computed(() => selectedHarness.value.files[activeFile.value] || selectedHarness.value.files[0])
const examplePrompt = `Build a simple Python microservice in the current workspace that lets clients create, read, update and delete users stored in PostgreSQL and returns JSON. Add a Dockerfile and a docker-compose.yml that builds the service image with one stable local tag (use the same tag on every rebuild, for example radar-users:dev) and runs the service with PostgreSQL.

Use Radar MCP to create a local Radar project, add an ecosystem that runs PostgreSQL and the service image you built, and write an end-to-end feature, plan and resources that exercise the JSON API and verify users are persisted.

Run the plan. If the service, image or tests fail, fix the code, rebuild the same image tag and rerun the same plan until it passes. Do not create a new image tag for each attempt.

Finish by writing the project README/description: use radar_save_project_readme to explain the architecture, API, Docker Compose build, image tag, PostgreSQL wiring and how to rerun the Radar plan; add a README in the Python workspace as well.`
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
.mcp-page { max-width: 1240px; }
.mcp-hero { position: relative; display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(0, .85fr); gap: 30px; align-items: center; margin-bottom: 26px; padding: 34px 34px 30px; overflow: hidden; border: 1px solid var(--line); border-radius: 22px; background: radial-gradient(90% 120% at 12% 0%, rgba(76, 158, 255, .21), transparent 58%), radial-gradient(65% 90% at 100% 24%, rgba(125, 92, 255, .17), transparent 62%), linear-gradient(145deg, #101d31, #0b1421 68%); box-shadow: 0 28px 70px -38px rgba(0, 0, 0, .9); }
.mcp-hero::before { content: ""; position: absolute; right: 7%; top: -150px; width: 440px; height: 440px; border: 1px solid rgba(118, 171, 255, .16); border-radius: 50%; box-shadow: 0 0 0 58px rgba(108, 151, 255, .035), 0 0 0 116px rgba(108, 151, 255, .025); pointer-events: none; }
.mcp-hero-copy, .mcp-hero-window { position: relative; z-index: 1; min-width: 0; }
.mcp-kicker { display: inline-flex; align-items: center; gap: 8px; color: #9ec0ff; font-family: var(--mono); font-size: 9px; letter-spacing: .14em; text-transform: uppercase; }
.mcp-kicker-dot { width: 6px; height: 6px; border-radius: 50%; background: #58dbab; box-shadow: 0 0 0 4px rgba(88, 219, 171, .12); }
.mcp-hero h1 { margin: 17px 0 16px; max-width: 680px; color: #f4f8ff; font-size: clamp(32px, 3.4vw, 48px); font-weight: 700; line-height: 1.04; letter-spacing: -.055em; }
.mcp-hero h1 span { color: #8fc2ff; }
.mcp-hero-copy > p { max-width: 650px; margin: 0; color: #aebdd2; font-size: 13px; line-height: 1.75; }
.mcp-hero-actions { display: flex; flex-wrap: wrap; gap: 9px; margin-top: 24px; }
.mcp-primary { height: 39px; padding: 0 16px; }
.mcp-secondary { height: 39px; padding: 0 14px; }
.mcp-hero-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 11px; margin-top: 24px; color: #879ab4; font-family: var(--mono); font-size: 9px; }
.mcp-hero-meta b { color: #e9f2ff; font-weight: 600; }
.mcp-hero-meta i { width: 3px; height: 3px; border-radius: 50%; background: #5d728e; }
.mcp-hero-compatible { display: flex; align-items: center; gap: 8px; margin-top: 19px; color: #73869f; font-family: var(--mono); font-size: 8.5px; text-transform: uppercase; letter-spacing: .08em; }
.mcp-hero-compatible .harness-icon { margin-left: 1px; }
.mcp-hero-window { border: 1px solid rgba(125, 157, 201, .32); border-radius: 13px; background: rgba(7, 14, 24, .8); box-shadow: 0 24px 50px -26px rgba(0, 0, 0, .9), inset 0 1px rgba(255, 255, 255, .06); overflow: hidden; transform: perspective(1200px) rotateY(-3deg); }
.mcp-window-bar { display: flex; align-items: center; gap: 10px; padding: 10px 13px; border-bottom: 1px solid rgba(125, 157, 201, .16); color: #7e93ae; font-family: var(--mono); font-size: 8px; }
.mcp-window-dots, .mcp-editor-dots { display: flex; gap: 4px; }
.mcp-window-dots i, .mcp-editor-dots i { width: 6px; height: 6px; border-radius: 50%; background: #31506f; }
.mcp-window-dots i:first-child { background: #e06a78; }
.mcp-window-dots i:nth-child(2) { background: #dfa85e; }
.mcp-window-dots i:last-child { background: #58c89d; }
.mcp-window-status { display: inline-flex; align-items: center; gap: 5px; margin-left: auto; color: #6fddb2; }
.mcp-window-status i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.mcp-hero-window pre { margin: 0; padding: 21px 20px 22px; overflow: auto; color: #c4d5ec; font-family: var(--mono); font-size: 9px; line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
.mcp-window-footer { display: flex; align-items: center; gap: 7px; padding: 10px 13px; border-top: 1px solid rgba(125, 157, 201, .16); color: #8398b3; font-family: var(--mono); font-size: 8px; }
.mcp-window-arrow { margin-left: auto; color: #6b85a5; }
.mcp-pulse { width: 5px; height: 5px; border-radius: 50%; background: #58dbab; box-shadow: 0 0 0 3px rgba(88, 219, 171, .12); }
.mcp-section { margin-bottom: 27px; }
.mcp-connect { scroll-margin-top: 90px; }
.mcp-section-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 28px; margin-bottom: 16px; padding: 0 2px; }
.mcp-section-head h2 { margin: 7px 0 0; color: #edf4ff; font-size: 25px; font-weight: 600; letter-spacing: -.045em; }
.mcp-section-head > p { max-width: 430px; margin: 0; color: var(--muted); font-size: 11px; line-height: 1.65; }
.mcp-section-head code { color: #a6c9ff; font-family: var(--mono); font-size: 9px; }
.mcp-tool-list { display: flex; flex-wrap: wrap; gap: 4px; }
.mcp-tool-list code { padding: 3px 5px; border: 1px solid rgba(125, 145, 175, .16); border-radius: 4px; color: #8ca4c1; background: rgba(255, 255, 255, .022); font-family: var(--mono); font-size: 7.5px; }
.mcp-harness-layout { display: grid; grid-template-columns: 250px minmax(0, 1fr); gap: 14px; }
.mcp-harness-list { display: flex; flex-direction: column; gap: 5px; }
.mcp-harness-option { display: flex; align-items: center; gap: 10px; width: 100%; padding: 10px 10px; border: 1px solid transparent; border-radius: 10px; color: var(--text-2); background: transparent; font: inherit; text-align: left; cursor: pointer; transition: background .16s ease, border-color .16s ease; }
.mcp-harness-option:hover { background: rgba(255, 255, 255, .035); }
.mcp-harness-option.active { border-color: rgba(76, 158, 255, .28); background: rgba(76, 158, 255, .09); box-shadow: inset 2px 0 0 #4c9eff; }
.mcp-harness-option-copy { display: grid; gap: 3px; min-width: 0; }
.mcp-harness-option-copy strong { overflow: hidden; color: #e7f1ff; font-size: 11.5px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.mcp-harness-option-copy small { color: #778ba7; font-family: var(--mono); font-size: 8px; }
.mcp-harness-option-arrow { margin-left: auto; color: #55718f; }
.mcp-harness-option.active .mcp-harness-option-arrow { color: #8fc2ff; }
.mcp-harness-detail { min-width: 0; padding: 17px 18px 18px; border: 1px solid var(--line); border-radius: 13px; background: linear-gradient(150deg, rgba(255, 255, 255, .035), rgba(255, 255, 255, .01)); }
.mcp-harness-head { display: flex; align-items: flex-start; gap: 15px; }
.mcp-harness-head h2 { margin: 5px 0 6px; color: #eef5ff; font-size: 19px; letter-spacing: -.025em; }
.mcp-harness-head p { max-width: 630px; margin: 0; color: #899bb3; font-size: 10.5px; line-height: 1.6; }
.mcp-steps { margin: 17px 0 17px; padding-left: 18px; color: #b3c3d8; font-size: 10.5px; line-height: 1.7; }
.mcp-steps li + li { margin-top: 6px; }
.mcp-editor { overflow: hidden; border: 1px solid rgba(125, 157, 201, .28); border-radius: 10px; background: #08111d; }
.mcp-editor-head { display: flex; align-items: center; gap: 12px; min-height: 38px; padding: 0 10px; border-bottom: 1px solid rgba(125, 157, 201, .15); }
.mcp-editor-tabs { display: flex; align-self: stretch; min-width: 0; overflow-x: auto; }
.mcp-editor-tab { padding: 0 11px; border: 0; border-bottom: 2px solid transparent; color: #7288a5; background: transparent; font-family: var(--mono); font-size: 8px; cursor: pointer; }
.mcp-editor-tab.active { border-bottom-color: #4c9eff; color: #dbeaff; }
.mcp-editor-copy { flex: none; margin-left: auto; padding: 4px 7px; border: 1px solid rgba(76, 158, 255, .25); border-radius: 4px; color: #a8ccff; background: rgba(76, 158, 255, .08); font-family: var(--mono); font-size: 8px; cursor: pointer; }
.mcp-editor pre, .mcp-prompt-card pre { margin: 0; padding: 18px 16px; overflow: auto; color: #c4d6ee; font-family: var(--mono); font-size: 9px; line-height: 1.75; white-space: pre-wrap; overflow-wrap: anywhere; }
.mcp-prompt-card { overflow: hidden; border: 1px solid rgba(76, 158, 255, .24); border-radius: 13px; background: linear-gradient(135deg, rgba(76, 158, 255, .09), rgba(125, 92, 255, .055)); }
.mcp-prompt-head { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 14px 17px 10px; }
.mcp-prompt-head h2 { margin: 5px 0 0; color: #e9f2ff; font-size: 16px; }
.mcp-prompt-card pre { padding: 0 17px 17px; color: #c3d5ed; font-size: 10.5px; white-space: pre-wrap; overflow-wrap: anywhere; }
.mcp-copy-button { height: 28px; padding: 0 9px; font-size: 8px; }
.mcp-tool-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.mcp-tool-card { padding: 13px 14px 14px; border: 1px solid var(--line); border-radius: 10px; background: rgba(255, 255, 255, .018); }
.mcp-tool-card-head { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; color: #a8c9ff; }
.mcp-tool-card-head h3 { margin: 0; color: #dfeafb; font-size: 11.5px; font-weight: 600; }
.mcp-tool-list code { padding: 3px 5px; }
@media (max-width: 900px) { .mcp-hero { grid-template-columns: 1fr; padding: 30px 26px 27px; } .mcp-hero-window { transform: none; } .mcp-harness-layout { grid-template-columns: 1fr; } .mcp-harness-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); } .mcp-section-head { align-items: flex-start; flex-direction: column; gap: 8px; } }
@media (max-width: 640px) { .mcp-hero-actions .btn { width: 100%; } .mcp-harness-list, .mcp-tool-grid { grid-template-columns: 1fr; } .mcp-hero-compatible { flex-wrap: wrap; } }
</style>
