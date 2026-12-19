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
import { reactive } from 'vue'

export const planPanel = reactive({
  visible: false,
  project: '',
  onlyPlan: '',
  onlyPlanName: '',
  includeTemporary: false,
  open: false,
  reveal: 0,
  focusPlan: '',
  context: 0,
})

export function showPlanPanel(input: {
  project: string
  onlyPlan?: string
  onlyPlanName?: string
  includeTemporary?: boolean
  open?: boolean
  focusPlan?: string
  unfold?: boolean
}) {
  planPanel.visible = true
  planPanel.project = input.project
  planPanel.onlyPlan = input.onlyPlan || ''
  planPanel.onlyPlanName = input.onlyPlanName || ''
  planPanel.includeTemporary = Boolean(input.includeTemporary)
  if (input.open !== undefined) planPanel.open = input.open
  planPanel.focusPlan = input.focusPlan || ''
  planPanel.context += 1
  planPanel.reveal = input.unfold ? planPanel.reveal + 1 : 0
}
