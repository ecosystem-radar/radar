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

import type { SyntaxToken } from './scopes'

export type TokenizerKey = 'rfl' | 'json' | 'yaml' | 'python' | 'plain'

const RFL_STEP = /^(Given|When|Then|And|But)\b/
const RFL_HEADER = /^(Feature|Scenario Outline|Scenario|Background|Aliases|Before every feature)\b/
const RFL_HEADER_SCOPES: Record<string, string> = {
  Feature: 'keyword.control.feature.rfl',
  Scenario: 'keyword.control.scenario.rfl',
  'Scenario Outline': 'keyword.control.scenario.rfl',
  Background: 'keyword.control.background.rfl',
  Aliases: 'keyword.control.aliases.rfl',
  'Before every feature': 'keyword.control.background.rfl'
}
const RFL_STEP_SCOPES: Record<string, string> = {
  Given: 'keyword.control.step.given.rfl',
  When: 'keyword.control.step.when.rfl',
  Then: 'keyword.control.step.then.rfl',
  And: 'keyword.control.step.and.rfl',
  But: 'keyword.control.step.but.rfl'
}

function token(tokens: SyntaxToken[], from: number, to: number, scope: string) {
  if (to > from) tokens.push({ from, to, scope })
}

function scanStringsAndNumbers(tokens: SyntaxToken[], text: string, offset: number, stringScope = 'string.quoted', numberScope = 'constant.numeric') {
  let index = 0
  while (index < text.length) {
    const char = text[index]
    if (char === "'" || char === '"') {
      const start = index
      const quote = char
      index++
      while (index < text.length && text[index] !== quote) {
        if (text[index] === '\\') index++
        index++
      }
      index = Math.min(text.length, index + 1)
      token(tokens, offset + start, offset + index, stringScope)
      continue
    }
    if (char === '#' && (index === 0 || /\s/.test(text[index - 1]))) {
      token(tokens, offset + index, offset + text.length, 'comment.line.number-sign.rfl')
      break
    }
    if (/\d/.test(char) && (index === 0 || !/[A-Za-z_$]/.test(text[index - 1]))) {
      const start = index
      while (index < text.length && /[0-9A-Za-z_.+-]/.test(text[index])) index++
      const value = text.slice(start, index)
      token(tokens, offset + start, offset + index, /^\d+(\.\d+)*$/.test(value) ? numberScope : 'constant.numeric.version.rfl')
      continue
    }
    index++
  }
}

function rfl(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let offset = 0
  let inAliases = false
  for (const line of source.split('\n')) {
    const trimmed = line.trim()
    const leading = line.length - line.trimStart().length
    if (!trimmed) {
      inAliases = false
      offset += line.length + 1
      continue
    }
    if (trimmed.startsWith('#')) {
      token(tokens, offset + leading, offset + line.length, 'comment.line.number-sign.rfl')
      offset += line.length + 1
      continue
    }
    if (inAliases && (line.startsWith(' ') || line.startsWith('\t'))) {
      const colon = line.indexOf(':')
      if (colon > leading) token(tokens, offset + leading, offset + colon, 'variable.other.alias.rfl')
    }
    if (/^[A-Za-z]/.test(trimmed)) {
      const header = RFL_HEADER.exec(trimmed)
      if (header) {
        token(tokens, offset + leading, offset + leading + header[1].length, RFL_HEADER_SCOPES[header[1]])
        if (header[1] === 'Aliases') inAliases = true
      } else {
        const step = RFL_STEP.exec(trimmed)
        if (step) token(tokens, offset + leading, offset + leading + step[1].length, RFL_STEP_SCOPES[step[1]])
        else if (trimmed.startsWith('import ')) {
          token(tokens, offset + leading, offset + leading + 6, 'keyword.control.import.rfl')
          const rest = trimmed.slice(6)
          const restOffset = offset + leading + 6
          const at = rest.indexOf('@')
          const packageEnd = at >= 0 ? restOffset + at : restOffset + rest.length
          token(tokens, restOffset, packageEnd, 'entity.name.type.rfl')
          if (at >= 0) {
            const versionStart = restOffset + at + 1
            token(tokens, versionStart, restOffset + rest.length, 'constant.numeric.version.rfl')
          }
        } else {
          const runtime = /^runtime\s*:/.exec(trimmed)
          if (runtime) token(tokens, offset + leading, offset + leading + 7, 'keyword.other.runtime.rfl')
        }
      }
    }
    const bodyStart = headerPrefixLength(trimmed)
    scanStringsAndNumbers(tokens, line.slice(bodyStart), offset + bodyStart, 'string.quoted.rfl')
    offset += line.length + 1
  }
  return tokens
}

function headerPrefixLength(trimmed: string): number {
  const header = /^(Feature|Scenario Outline|Scenario|Background|Aliases|Before every feature|Given|When|Then|And|But|import|runtime)\b/.exec(trimmed)
  return header ? header[0].length : 0
}

function json(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let index = 0
  while (index < source.length) {
    const char = source[index]
    if (char === '"') {
      const start = index++
      while (index < source.length) {
        if (source[index] === '\\') index += 2
        else if (source[index++] === '"') break
      }
      let next = index
      while (next < source.length && /\s/.test(source[next])) next++
      token(tokens, start, index, source[next] === ':' ? 'support.type.property-name.json' : 'string.quoted.double.json')
      continue
    }
    if (source.startsWith('true', index) || source.startsWith('false', index) || source.startsWith('null', index)) {
      const value = source.startsWith('true', index) ? 'true' : source.startsWith('false', index) ? 'false' : 'null'
      token(tokens, index, index + value.length, 'constant.language.json')
      index += value.length
      continue
    }
    if (/[-0-9]/.test(char)) {
      const start = index
      while (index < source.length && /[-+0-9.eE]/.test(source[index])) index++
      token(tokens, start, index, 'constant.numeric.json')
      continue
    }
    if ('{}[],:'.includes(char)) token(tokens, index, index + 1, 'punctuation')
    index++
  }
  return tokens
}

function yaml(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let offset = 0
  for (const line of source.split('\n')) {
    const trimmed = line.trim()
    if (trimmed.startsWith('#')) {
      token(tokens, offset, offset + line.length, 'comment.line.number-sign.yaml')
    } else {
      const key = /^(\s*(?:-\s+)?)([^:#\n]+):/.exec(line)
      if (key) {
        const start = offset + key[1].length
        token(tokens, start, start + key[2].trimEnd().length, 'entity.name.tag.yaml')
      }
      let index = 0
      while (index < line.length) {
        if (line[index] === '#') {
          token(tokens, offset + index, offset + line.length, 'comment.line.number-sign.yaml')
          break
        }
        if (line[index] === "'" || line[index] === '"') {
          const start = index
          const quote = line[index++]
          while (index < line.length && line[index] !== quote) index++
          token(tokens, offset + start, offset + Math.min(line.length, index + 1), 'string.unquoted.yaml')
        } else if (/\d/.test(line[index]) && (index === 0 || /[\s:[,-]/.test(line[index - 1]))) {
          const start = index
          while (index < line.length && /[0-9._-]/.test(line[index])) index++
          token(tokens, offset + start, offset + index, 'constant.numeric.yaml')
          continue
        }
        index++
      }
    }
    offset += line.length + 1
  }
  return tokens
}

const PYTHON_KEYWORDS = new Set(['and', 'as', 'assert', 'async', 'await', 'break', 'class', 'continue', 'def', 'del', 'elif', 'else', 'except', 'False', 'finally', 'for', 'from', 'global', 'if', 'import', 'in', 'is', 'lambda', 'None', 'nonlocal', 'not', 'or', 'pass', 'raise', 'return', 'True', 'try', 'while', 'with', 'yield'])

function python(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let index = 0
  while (index < source.length) {
    const char = source[index]
    if (char === '#') {
      const start = index
      while (index < source.length && source[index] !== '\n') index++
      token(tokens, start, index, 'comment.line.number-sign.python')
      continue
    }
    if (char === "'" || char === '"') {
      const start = index
      const quote = source.slice(index, index + 3) === char.repeat(3) ? char.repeat(3) : char
      index += quote.length
      while (index < source.length && !source.startsWith(quote, index)) {
        if (source[index] === '\\') index++
        index++
      }
      index = Math.min(source.length, index + quote.length)
      token(tokens, start, index, 'string.quoted.python')
      continue
    }
    if (char === '@' && /[A-Za-z_]/.test(source[index + 1] || '')) {
      const start = index++
      while (index < source.length && /[A-Za-z0-9_.]/.test(source[index])) index++
      token(tokens, start, index, 'entity.name.function')
      continue
    }
    if (/[A-Za-z_]/.test(char)) {
      const start = index
      while (index < source.length && /[A-Za-z0-9_]/.test(source[index])) index++
      const word = source.slice(start, index)
      if (PYTHON_KEYWORDS.has(word)) {
        token(tokens, start, index, ['def', 'class'].includes(word) ? 'storage' : 'keyword.control')
        if (word === 'def' || word === 'class') {
          let next = index
          while (next < source.length && /\s/.test(source[next])) next++
          const nameStart = next
          while (next < source.length && /[A-Za-z0-9_]/.test(source[next])) next++
          token(tokens, nameStart, next, 'entity.name.function.python')
        }
      }
      continue
    }
    if (/\d/.test(char)) {
      const start = index
      while (index < source.length && /[0-9.eExXa-fA-F_]/.test(source[index])) index++
      token(tokens, start, index, 'constant.numeric.python')
      continue
    }
    if ('()[]{}:,.=+-*/%<>!&|^~'.includes(char)) token(tokens, index, index + 1, 'punctuation')
    index++
  }
  return tokens
}

export function tokenize(source: string, language: TokenizerKey): SyntaxToken[] {
  const tokens = language === 'rfl' ? rfl(source) : language === 'json' ? json(source) : language === 'yaml' ? yaml(source) : language === 'python' ? python(source) : []
  return normalize(tokens)
}

function normalize(tokens: SyntaxToken[]): SyntaxToken[] {
  const result: SyntaxToken[] = []
  tokens.sort((a, b) => a.from - b.from || b.to - a.to)
  let end = -1
  for (const token of tokens) {
    const from = Math.max(token.from, end)
    if (from >= token.to) continue
    result.push({ ...token, from })
    end = token.to
  }
  return result
}

export function languageForPath(path: string): TokenizerKey {
  const extension = path.slice(path.lastIndexOf('.')).toLowerCase()
  if (extension === '.rfl') return 'rfl'
  if (extension === '.json') return 'json'
  if (extension === '.yaml' || extension === '.yml') return 'yaml'
  if (extension === '.py') return 'python'
  return 'plain'
}
