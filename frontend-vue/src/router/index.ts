/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/projects' },
  { path: '/ai/mcp', alias: '/ai/mcp.html', name: 'ai-mcp', component: () => import('../views/AiMcpView.vue'), meta: { title: 'MCP Radar', crumbs: ['AI', 'MCP Radar'], page: 'ai-mcp' } },
  { path: '/projects', alias: '/projects.html', name: 'projects', component: () => import('../views/ProjectsView.vue'), meta: { title: 'Projects', crumbs: ['Projects'], page: 'projects' } },
  { path: '/project', alias: '/project.html', name: 'project', component: () => import('../views/ProjectView.vue'), meta: { title: 'Project', crumbs: ['Projects'], page: 'project', projectTree: true } },
  { path: '/project-settings', alias: '/project-settings.html', name: 'project-settings', component: () => import('../views/ProjectSettingsView.vue'), meta: { title: 'Project settings', crumbs: ['Projects', 'Settings'], page: 'project', projectTree: true } },
  { path: '/project-cicd', alias: '/project-cicd.html', name: 'project-cicd', component: () => import('../views/ProjectCicdView.vue'), meta: { title: 'CI/CD', crumbs: ['Projects', 'CI/CD'], page: 'project', projectTree: true } },
  { path: '/project-pipelines', alias: '/project-pipelines.html', name: 'project-pipelines', component: () => import('../views/ProjectPipelinesView.vue'), meta: { title: 'Pipelines', crumbs: ['Projects', 'CI/CD', 'Pipelines'], page: 'project', projectTree: true } },
  { path: '/feature-edit', alias: '/feature-edit.html', name: 'feature-edit', component: () => import('../views/FeatureEditorView.vue'), meta: { title: 'Feature', crumbs: ['Projects', 'Features', 'Edit'], page: 'feature-edit', projectTree: true } },
  { path: '/plan-edit', alias: '/plan-edit.html', name: 'plan-edit', component: () => import('../views/PlanEditorView.vue'), meta: { title: 'Plan', crumbs: ['Projects', 'Plans', 'Edit'], page: 'plan-edit', projectTree: true } },
  { path: '/ecosystem-edit', alias: '/ecosystem-edit.html', name: 'ecosystem-edit', component: () => import('../views/EcosystemEditorView.vue'), meta: { title: 'Ecosystem', crumbs: ['Projects', 'Ecosystems', 'Edit'], page: 'ecosystem-edit', projectTree: true } },
  { path: '/resource-edit', alias: '/resource-edit.html', name: 'resource-edit', component: () => import('../views/ResourceEditorView.vue'), meta: { title: 'Resource', crumbs: ['Projects', 'Resources', 'Edit'], page: 'resource-edit', projectTree: true } },
  { path: '/radar-hub', alias: '/radar-hub.html', name: 'radar-hub', component: () => import('../views/RadarHubView.vue'), meta: { title: 'Radar Hub', crumbs: ['Radar Hub'], page: 'radar-hub', library: true } },
  { path: '/radar-hub/:kind/:first/:second/:third?', name: 'radar-hub-item', component: () => import('../views/RadarHubItemView.vue'), meta: { title: 'Radar Hub', crumbs: ['Radar Hub'], page: 'radar-hub-item', library: true } },
  { path: '/eco-units', alias: '/eco-units.html', redirect: { path: '/radar-hub', query: { kind: 'units' } } },
  { path: '/scan-steps', alias: '/scan-steps.html', redirect: { path: '/radar-hub', query: { kind: 'steps' } } },
  { path: '/runtimes', alias: '/runtimes.html', redirect: { path: '/radar-hub', query: { kind: 'runtimes' } } },
  { path: '/eco-unit-view', alias: '/eco-unit-view.html', name: 'eco-unit-view', component: () => import('../views/UnitView.vue'), meta: { title: 'Unit', crumbs: ['Radar Hub', 'Unit'], page: 'eco-unit-view', library: true } },
  { path: '/step-view', alias: '/step-view.html', name: 'step-view', component: () => import('../views/StepView.vue'), meta: { title: 'Step', crumbs: ['Radar Hub', 'Step'], page: 'step-view', library: true } },
  { path: '/runtimes-manage', alias: '/runtimes-manage.html', name: 'runtimes-manage', component: () => import('../views/RuntimesView.vue'), meta: { title: 'Manage runtimes', crumbs: ['Radar Hub', 'Manage runtimes'], page: 'runtimes-manage', library: true } },
  { path: '/settings', alias: '/settings.html', name: 'settings', component: () => import('../views/SettingsView.vue'), meta: { title: 'Settings', crumbs: ['Settings'], page: 'settings' } },
  { path: '/:pathMatch(.*)*', redirect: '/projects' },
]
const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(_to, _from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0, left: 0 }
  },
})
router.afterEach((to) => {
  document.title = `Radar · ${String(to.meta.title || 'Control room')}`
  document.body.dataset.page = 'vue'
  document.body.dataset.editor = ['feature-edit', 'plan-edit', 'ecosystem-edit', 'resource-edit'].includes(String(to.name)) ? 'true' : 'false'
})
export default router
