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

export interface SyntaxToken {
  from: number
  to: number
  scope: string
}

export const SCOPES = [
  'comment',
  'comment.line.number-sign.rfl',
  'comment.line.number-sign.yaml',
  'comment.line.number-sign.python',
  'string',
  'string.quoted',
  'string.quoted.rfl',
  'string.quoted.double.json',
  'string.quoted.python',
  'string.unquoted.yaml',
  'constant.numeric',
  'constant.numeric.version',
  'constant.numeric.version.rfl',
  'constant.numeric.version.import.rfl',
  'constant.numeric.json',
  'constant.numeric.yaml',
  'constant.numeric.python',
  'constant.language',
  'constant.language.json',
  'constant.language.yaml',
  'keyword',
  'keyword.control',
  'keyword.control.featureId.rfl',
  'keyword.control.scenario.rfl',
  'keyword.control.background.rfl',
  'keyword.control.aliases.rfl',
  'keyword.control.step.rfl',
  'keyword.control.step.given.rfl',
  'keyword.control.step.when.rfl',
  'keyword.control.step.then.rfl',
  'keyword.control.step.and.rfl',
  'keyword.control.step.but.rfl',
  'keyword.control.import.rfl',
  'keyword.other.runtime.rfl',
  'variable.other.alias.rfl',
  'variable',
  'variable.parameter',
  'variable.other.property',
  'entity.name.type',
  'entity.name.type.rfl',
  'entity.name.function',
  'entity.name.function.python',
  'entity.name.tag.yaml',
  'support.type.property-name',
  'support.type.property-name.json',
  'support.function',
  'storage',
  'punctuation',
  'constant.numeric.code',
  'constant.language.code',
  'entity.name.tag.xml',
  'entity.name.tag.html',
  'support.type.property-name.css',
  'markup.heading.markdown',
  'markup.raw.markdown',
  'invalid',
  'text.plain'
] as const

export function scopeClass(scope: string): string {
  return `cm-scope-${scope.replace(/[^a-zA-Z0-9]+/g, '-').replace(/(^-|-$)/g, '')}`
}
