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
  { path: '/', redirect: '/ground' },
  { path: '/projects', alias: '/projects.html', name: 'projects', component: () => import('../views/ProjectsView.vue'), meta: { title: 'Projects', crumbs: ['Projects'], page: 'projects' } },
  { path: '/project', alias: '/project.html', name: 'project', component: () => import('../views/ProjectView.vue'), meta: { title: 'Project', crumbs: ['Projects'], page: 'project', projectTree: true } },
  { path: '/project-settings', alias: '/project-settings.html', name: 'project-settings', component: () => import('../views/ProjectSettingsView.vue'), meta: { title: 'Project settings', crumbs: ['Projects', 'Settings'], page: 'project', projectTree: true } },
  { path: '/project-cicd', alias: '/project-cicd.html', name: 'project-cicd', component: () => import('../views/ProjectCicdView.vue'), meta: { title: 'CI/CD', crumbs: ['Projects', 'CI/CD'], page: 'project', projectTree: true } },
  { path: '/project-create', alias: '/project-create.html', name: 'project-create', component: () => import('../views/ProjectCreateView.vue'), meta: { title: 'Add project', crumbs: ['Projects', 'Add'], page: 'project-create' } },
  { path: '/feature-edit', alias: '/feature-edit.html', name: 'feature-edit', component: () => import('../views/FeatureEditorView.vue'), meta: { title: 'Feature', crumbs: ['Projects', 'Features', 'Edit'], page: 'feature-edit', projectTree: true } },
  { path: '/plan-edit', alias: '/plan-edit.html', name: 'plan-edit', component: () => import('../views/PlanEditorView.vue'), meta: { title: 'Plan', crumbs: ['Projects', 'Plans', 'Edit'], page: 'plan-edit', projectTree: true } },
  { path: '/ecosystem-edit', alias: '/ecosystem-edit.html', name: 'ecosystem-edit', component: () => import('../views/EcosystemEditorView.vue'), meta: { title: 'Ecosystem', crumbs: ['Projects', 'Ecosystems', 'Edit'], page: 'ecosystem-edit', projectTree: true } },
  { path: '/resource-edit', alias: '/resource-edit.html', name: 'resource-edit', component: () => import('../views/ResourceEditorView.vue'), meta: { title: 'Resource', crumbs: ['Projects', 'Resources', 'Edit'], page: 'resource-edit', projectTree: true } },
  { path: '/eco-units', alias: '/eco-units.html', name: 'eco-units', component: () => import('../views/UnitsView.vue'), meta: { title: 'Units library', crumbs: ['Units library'], page: 'eco-units' } },
  { path: '/eco-unit-view', alias: '/eco-unit-view.html', name: 'eco-unit-view', component: () => import('../views/UnitView.vue'), meta: { title: 'Unit', crumbs: ['Units library', 'Definition'], page: 'eco-unit-view' } },
  { path: '/scan-steps', alias: '/scan-steps.html', name: 'scan-steps', component: () => import('../views/StepsView.vue'), meta: { title: 'Steps library', crumbs: ['Steps library'], page: 'scan-steps' } },
  { path: '/step-view', alias: '/step-view.html', name: 'step-view', component: () => import('../views/StepView.vue'), meta: { title: 'Step', crumbs: ['Steps library', 'Definition'], page: 'step-view' } },
  { path: '/runtimes', alias: '/runtimes.html', name: 'runtimes', component: () => import('../views/RuntimesView.vue'), meta: { title: 'Runtimes', crumbs: ['Runtimes'], page: 'runtimes' } },
  { path: '/ground', alias: '/ground.html', name: 'ground', component: () => import('../views/GroundView.vue'), meta: { title: 'Control panel', crumbs: ['Control panel'], page: 'ground' } },
  { path: '/chat-console', alias: '/chat-console.html', name: 'chat-console', component: () => import('../views/ChatConsoleView.vue'), meta: { title: 'AI console', crumbs: ['AI console'], page: 'chat-console' } },
  { path: '/faq', alias: '/faq.html', name: 'faq', component: () => import('../views/FaqView.vue'), meta: { title: 'F.A.Q.', crumbs: ['F.A.Q.'], page: 'faq', bare: true } },
  { path: '/settings', alias: '/settings.html', name: 'settings', component: () => import('../views/SettingsView.vue'), meta: { title: 'Settings', crumbs: ['Settings'], page: 'settings' } },
  { path: '/:pathMatch(.*)*', redirect: '/projects' },
]
const router = createRouter({ history: createWebHistory(), routes })
router.afterEach((to) => {
  document.title = `Radar · ${String(to.meta.title || 'Control room')}`
  document.body.dataset.page = to.meta.bare ? 'faq' : 'vue'
  document.body.dataset.editor = ['feature-edit', 'plan-edit', 'ecosystem-edit', 'resource-edit'].includes(String(to.name)) ? 'true' : 'false'
})
export default router
