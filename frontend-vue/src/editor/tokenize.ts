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

export type TokenizerKey =
  | 'rfl' | 'json' | 'yaml' | 'python' | 'plain'
  | 'javascript' | 'typescript' | 'java' | 'kotlin' | 'groovy' | 'csharp'
  | 'cpp' | 'go' | 'rust' | 'ruby' | 'php' | 'sql' | 'graphql'
  | 'xml' | 'html' | 'css' | 'scss' | 'markdown' | 'shell' | 'dockerfile'
  | 'toml' | 'ini' | 'properties' | 'csv' | 'tsv'
  | 'protobuf' | 'avro' | 'thrift' | 'json5' | 'jsonc' | 'jsonl' | 'har' | 'xquery' | 'xslt' | 'xsd'

const RFL_STEP = /^(Given|When|Then|And|But)\b/
const RFL_HEADER = /^(Feature|Scenario Outline|Scenario|Background|Aliases|Before every feature)\b/
const RFL_HEADER_SCOPES: Record<string, string> = {
  Feature: 'keyword.control.featureId.rfl',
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
            token(tokens, versionStart, restOffset + rest.length, 'constant.numeric.version.import.rfl')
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
    if (/[A-Za-z_$]/.test(char)) {
      const start = index
      while (index < source.length && /[A-Za-z0-9_$]/.test(source[index])) index++
      let next = index
      while (next < source.length && /\s/.test(source[next])) next++
      if (source[next] === ':') token(tokens, start, index, 'support.type.property-name.json')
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
        } else if (/[A-Za-z]/.test(line[index]) && (index === 0 || /[\s:[,-]/.test(line[index - 1]))) {
          const start = index
          while (index < line.length && /[A-Za-z0-9_-]/.test(line[index])) index++
          if (['true', 'false', 'null', '~', 'yes', 'no'].includes(line.slice(start, index))) token(tokens, offset + start, offset + index, 'constant.language.yaml')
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


const CODE_KEYWORDS: Record<string, string[]> = {
  javascript: ['break', 'case', 'catch', 'class', 'const', 'continue', 'debugger', 'default', 'delete', 'do', 'else', 'export', 'extends', 'finally', 'for', 'function', 'if', 'import', 'in', 'instanceof', 'let', 'new', 'return', 'super', 'switch', 'this', 'throw', 'try', 'typeof', 'var', 'void', 'while', 'with', 'yield', 'async', 'await', 'static', 'from', 'of', 'true', 'false', 'null', 'undefined'],
  typescript: ['break', 'case', 'catch', 'class', 'const', 'continue', 'default', 'delete', 'do', 'else', 'export', 'extends', 'finally', 'for', 'from', 'function', 'if', 'implements', 'import', 'in', 'interface', 'let', 'namespace', 'new', 'of', 'private', 'protected', 'public', 'readonly', 'return', 'static', 'super', 'switch', 'this', 'throw', 'try', 'type', 'typeof', 'var', 'while', 'as', 'async', 'await', 'enum', 'true', 'false', 'null', 'undefined'],
  java: ['abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class', 'const', 'continue', 'default', 'do', 'double', 'else', 'enum', 'extends', 'final', 'finally', 'float', 'for', 'if', 'implements', 'import', 'instanceof', 'int', 'interface', 'long', 'native', 'new', 'package', 'private', 'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this', 'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while', 'true', 'false', 'null', 'record', 'sealed', 'var'],
  kotlin: ['as', 'break', 'class', 'continue', 'do', 'else', 'false', 'for', 'fun', 'if', 'in', 'interface', 'is', 'null', 'object', 'package', 'return', 'super', 'this', 'throw', 'true', 'try', 'typealias', 'typeof', 'val', 'var', 'when', 'while', 'by', 'catch', 'constructor', 'delegate', 'dynamic', 'field', 'file', 'finally', 'get', 'import', 'init', 'param', 'property', 'receiver', 'set', 'setparam', 'where', 'actual', 'abstract', 'annotation', 'companion', 'const', 'crossinline', 'data', 'enum', 'expect', 'external', 'final', 'infix', 'inline', 'inner', 'internal', 'lateinit', 'noinline', 'open', 'operator', 'out', 'override', 'private', 'protected', 'public', 'reified', 'sealed', 'suspend', 'tailrec', 'vararg'],
  groovy: ['as', 'assert', 'break', 'case', 'catch', 'class', 'const', 'continue', 'def', 'default', 'do', 'else', 'enum', 'extends', 'false', 'finally', 'for', 'if', 'implements', 'import', 'in', 'instanceof', 'interface', 'new', 'null', 'package', 'return', 'super', 'switch', 'this', 'throw', 'throws', 'trait', 'true', 'try', 'while'],
  csharp: ['abstract', 'as', 'base', 'bool', 'break', 'byte', 'case', 'catch', 'char', 'checked', 'class', 'const', 'continue', 'decimal', 'default', 'delegate', 'do', 'double', 'else', 'enum', 'event', 'explicit', 'extern', 'false', 'finally', 'fixed', 'float', 'for', 'foreach', 'goto', 'if', 'implicit', 'in', 'int', 'interface', 'internal', 'is', 'lock', 'long', 'namespace', 'new', 'null', 'object', 'operator', 'out', 'override', 'params', 'private', 'protected', 'public', 'readonly', 'ref', 'return', 'sbyte', 'sealed', 'short', 'sizeof', 'stackalloc', 'static', 'string', 'struct', 'switch', 'this', 'throw', 'true', 'try', 'typeof', 'uint', 'ulong', 'unchecked', 'unsafe', 'ushort', 'using', 'var', 'virtual', 'void', 'volatile', 'while'],
  cpp: ['alignas', 'alignof', 'auto', 'bool', 'break', 'case', 'catch', 'char', 'class', 'const', 'constexpr', 'continue', 'decltype', 'default', 'delete', 'do', 'double', 'else', 'enum', 'explicit', 'extern', 'false', 'float', 'for', 'friend', 'if', 'inline', 'int', 'long', 'namespace', 'new', 'noexcept', 'nullptr', 'operator', 'private', 'protected', 'public', 'return', 'short', 'sizeof', 'static', 'struct', 'switch', 'template', 'this', 'throw', 'true', 'try', 'typedef', 'typename', 'union', 'unsigned', 'using', 'virtual', 'void', 'volatile', 'while', 'include', 'define'],
  go: ['break', 'case', 'chan', 'const', 'continue', 'default', 'defer', 'else', 'fallthrough', 'for', 'func', 'go', 'goto', 'if', 'import', 'interface', 'map', 'package', 'range', 'return', 'select', 'struct', 'switch', 'type', 'var', 'true', 'false', 'nil'],
  rust: ['as', 'async', 'await', 'break', 'const', 'continue', 'crate', 'dyn', 'else', 'enum', 'extern', 'false', 'fn', 'for', 'if', 'impl', 'in', 'let', 'loop', 'match', 'mod', 'move', 'mut', 'pub', 'ref', 'return', 'self', 'Self', 'static', 'struct', 'super', 'trait', 'true', 'type', 'unsafe', 'use', 'where', 'while'],
  ruby: ['BEGIN', 'END', 'alias', 'and', 'begin', 'break', 'case', 'class', 'def', 'defined?', 'do', 'else', 'elsif', 'end', 'ensure', 'false', 'for', 'if', 'in', 'module', 'next', 'nil', 'not', 'or', 'redo', 'rescue', 'retry', 'return', 'self', 'super', 'then', 'true', 'undef', 'unless', 'until', 'when', 'while', 'yield'],
  php: ['abstract', 'and', 'array', 'as', 'break', 'callable', 'case', 'catch', 'class', 'clone', 'const', 'continue', 'declare', 'default', 'do', 'echo', 'else', 'elseif', 'empty', 'enddeclare', 'endfor', 'endforeach', 'endif', 'endswitch', 'endwhile', 'eval', 'exit', 'extends', 'final', 'finally', 'fn', 'for', 'foreach', 'function', 'global', 'goto', 'if', 'implements', 'include', 'include_once', 'instanceof', 'insteadof', 'interface', 'isset', 'list', 'match', 'namespace', 'new', 'or', 'print', 'private', 'protected', 'public', 'readonly', 'require', 'require_once', 'return', 'static', 'switch', 'throw', 'trait', 'try', 'unset', 'use', 'var', 'while', 'xor', 'yield', 'true', 'false', 'null'],
  protobuf: ['syntax', 'package', 'import', 'option', 'message', 'enum', 'service', 'rpc', 'returns', 'repeated', 'optional', 'required', 'reserved', 'oneof', 'map', 'stream', 'extend', 'group', 'true', 'false'],
  thrift: ['namespace', 'include', 'cpp_include', 'typedef', 'enum', 'senum', 'const', 'struct', 'union', 'exception', 'service', 'extends', 'required', 'optional', 'oneway', 'void', 'throws', 'list', 'set', 'map', 'true', 'false'],
  sql: ['add', 'all', 'alter', 'and', 'any', 'as', 'asc', 'backup', 'between', 'by', 'case', 'check', 'column', 'constraint', 'create', 'database', 'default', 'delete', 'desc', 'distinct', 'drop', 'exec', 'exists', 'foreign', 'from', 'full', 'group', 'having', 'in', 'index', 'inner', 'insert', 'into', 'is', 'join', 'key', 'left', 'like', 'limit', 'not', 'null', 'offset', 'on', 'or', 'order', 'outer', 'primary', 'procedure', 'right', 'rownum', 'select', 'set', 'table', 'top', 'truncate', 'union', 'unique', 'update', 'values', 'view', 'where', 'with', 'true', 'false'],
  graphql: ['query', 'mutation', 'subscription', 'fragment', 'on', 'type', 'interface', 'union', 'enum', 'input', 'scalar', 'schema', 'extend', 'directive', 'implements', 'true', 'false', 'null'],
  shell: ['if', 'then', 'else', 'elif', 'fi', 'for', 'while', 'until', 'do', 'done', 'case', 'esac', 'function', 'in', 'select', 'time', 'local', 'export', 'readonly', 'return', 'exit', 'echo', 'printf', 'cd', 'pwd', 'set', 'unset', 'shift', 'source', 'alias', 'true', 'false'],
  dockerfile: ['FROM', 'RUN', 'CMD', 'LABEL', 'MAINTAINER', 'EXPOSE', 'ENV', 'ADD', 'COPY', 'ENTRYPOINT', 'VOLUME', 'USER', 'WORKDIR', 'ARG', 'ONBUILD', 'STOPSIGNAL', 'HEALTHCHECK', 'SHELL']
}

function jsonLoose(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let index = 0
  while (index < source.length) {
    if (source.startsWith('//', index)) {
      const start = index
      while (index < source.length && source[index] !== '\n') index++
      token(tokens, start, index, 'comment')
      continue
    }
    if (source.startsWith('/*', index)) {
      const start = index
      const end = source.indexOf('*/', index + 2)
      index = end < 0 ? source.length : end + 2
      token(tokens, start, index, 'comment')
      continue
    }
    const char = source[index]
    if (char === '"' || char === "'") {
      const start = index++
      const quote = char
      while (index < source.length) {
        if (source[index] === '\\') index += 2
        else if (source[index++] === quote) break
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
    if (/[A-Za-z_$]/.test(char)) {
      const start = index
      while (index < source.length && /[A-Za-z0-9_$]/.test(source[index])) index++
      let next = index
      while (next < source.length && /\s/.test(source[next])) next++
      if (source[next] === ':') token(tokens, start, index, 'support.type.property-name.json')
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

function genericCode(source: string, language: string, lineComment = '//', hashComment = false): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  const keywords = new Set(CODE_KEYWORDS[language] || [])
  let index = 0
  while (index < source.length) {
    const char = source[index]
    if (char === '/' && source[index + 1] === '/') {
      const start = index
      while (index < source.length && source[index] !== '\n') index++
      token(tokens, start, index, 'comment')
      continue
    }
    if (char === '/' && source[index + 1] === '*') {
      const start = index
      index += 2
      while (index < source.length && !(source[index] === '*' && source[index + 1] === '/')) index++
      index = Math.min(source.length, index + 2)
      token(tokens, start, index, 'comment')
      continue
    }
    if (hashComment && char === '#') {
      const start = index
      while (index < source.length && source[index] !== '\n') index++
      token(tokens, start, index, 'comment')
      continue
    }
    if (char === '-' && source[index + 1] === '-' && language === 'sql') {
      const start = index
      while (index < source.length && source[index] !== '\n') index++
      token(tokens, start, index, 'comment')
      continue
    }
    if (char === "'" || char === '"' || char === '`') {
      const start = index
      const quote = char
      index++
      while (index < source.length) {
        if (source[index] === '\\') index += 2
        else if (source[index++] === quote) break
      }
      token(tokens, start, index, 'string.quoted')
      continue
    }
    if (/[0-9]/.test(char)) {
      const start = index
      while (index < source.length && /[0-9.eExXa-fA-F_]/.test(source[index])) index++
      token(tokens, start, index, 'constant.numeric.code')
      continue
    }
    if (/[A-Za-z_$@]/.test(char)) {
      const start = index
      while (index < source.length && /[A-Za-z0-9_$@.-]/.test(source[index])) index++
      const word = source.slice(start, index)
      if (keywords.has(word) || (language === 'dockerfile' && keywords.has(word.toUpperCase()))) token(tokens, start, index, 'keyword.control')
      else if (/^[A-Z][A-Za-z0-9_]*$/.test(word) && language !== 'shell') token(tokens, start, index, 'entity.name.type')
      continue
    }
    if ('()[]{}:,.=+-*/%<>!&|^~;'.includes(char)) token(tokens, index, index + 1, 'punctuation')
    index++
  }
  return tokens
}

function xml(source: string, html = false): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let index = 0
  while (index < source.length) {
    if (source.startsWith('<!--', index)) {
      const start = index
      const end = source.indexOf('-->', index + 4)
      index = end < 0 ? source.length : end + 3
      token(tokens, start, index, 'comment')
      continue
    }
    if (source[index] === '<') {
      const start = index
      index++
      if (source[index] === '/') index++
      const nameStart = index
      while (index < source.length && /[A-Za-z0-9:_-]/.test(source[index])) index++
      if (index > nameStart) token(tokens, nameStart, index, html ? 'entity.name.tag.html' : 'entity.name.tag.xml')
      while (index < source.length && source[index] !== '>') {
        if (source[index] === '"' || source[index] === "'") {
          const quote = source[index]
          const stringStart = index++
          while (index < source.length && source[index] !== quote) index++
          index = Math.min(source.length, index + 1)
          token(tokens, stringStart, index, 'string.quoted')
        } else if (/[A-Za-z:_-]/.test(source[index])) {
          const attrStart = index
          while (index < source.length && /[A-Za-z0-9:_-]/.test(source[index])) index++
          token(tokens, attrStart, index, 'entity.other.attribute-name')
        } else index++
      }
      index = Math.min(source.length, index + 1)
      token(tokens, start, start + 1, 'punctuation')
      continue
    }
    index++
  }
  return tokens
}

function markdown(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let offset = 0
  let fenced = false
  for (const line of source.split('\n')) {
    if (/^\s*```/.test(line)) {
      token(tokens, offset, offset + line.length, 'markup.raw.markdown')
      fenced = !fenced
    } else if (fenced) token(tokens, offset, offset + line.length, 'markup.raw.markdown')
    else if (/^\s*#{1,6}\s/.test(line)) token(tokens, offset, offset + line.length, 'markup.heading.markdown')
    else {
      let index = 0
      while (index < line.length) {
        if (line[index] === '`') {
          const start = index++
          while (index < line.length && line[index] !== '`') index++
          token(tokens, offset + start, offset + Math.min(line.length, index + 1), 'markup.raw.markdown')
        }
        index++
      }
    }
    offset += line.length + 1
  }
  return tokens
}

function keyValue(source: string): SyntaxToken[] {
  const tokens: SyntaxToken[] = []
  let offset = 0
  for (const line of source.split('\n')) {
    const trimmed = line.trim()
    if (!trimmed || trimmed.startsWith('#') || trimmed.startsWith(';')) {
      if (trimmed) token(tokens, offset, offset + line.length, 'comment')
    } else {
      const match = /^(\s*)([^=:#\n]+)([=:])/.exec(line)
      if (match) {
        const start = offset + match[1].length
        token(tokens, start, start + match[2].trimEnd().length, 'entity.name.tag')
      }
      scanStringsAndNumbers(tokens, line, offset, 'string.quoted', 'constant.numeric.code')
    }
    offset += line.length + 1
  }
  return tokens
}

export function tokenize(source: string, language: TokenizerKey): SyntaxToken[] {
  let tokens: SyntaxToken[] = []
  if (language === 'rfl') tokens = rfl(source)
  else if (language === 'json') tokens = json(source)
  else if (language === 'yaml') tokens = yaml(source)
  else if (language === 'python') tokens = python(source)
  else if (language === 'markdown') tokens = markdown(source)
  else if (language === 'xml' || language === 'html' || language === 'xquery' || language === 'xslt' || language === 'xsd') tokens = xml(source, language === 'html')
  else if (language === 'json5' || language === 'jsonc' || language === 'jsonl' || language === 'har' || language === 'avro') tokens = jsonLoose(source)
  else if (language === 'csv' || language === 'tsv' || language === 'plain') tokens = []
  else if (language === 'toml' || language === 'ini' || language === 'properties') tokens = keyValue(source)
  else tokens = genericCode(source, language, language === 'sql' ? '--' : '//', language === 'shell' || language === 'dockerfile' || language === 'graphql')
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

const EXTENSIONS: Record<string, TokenizerKey> = {
  '.rfl': 'rfl', '.json': 'json', '.yaml': 'yaml', '.yml': 'yaml', '.py': 'python', '.txt': 'plain',
  '.js': 'javascript', '.mjs': 'javascript', '.cjs': 'javascript', '.jsx': 'javascript',
  '.ts': 'typescript', '.tsx': 'typescript', '.java': 'java', '.kt': 'kotlin', '.kts': 'kotlin',
  '.groovy': 'groovy', '.cs': 'csharp', '.c': 'cpp', '.h': 'cpp', '.cpp': 'cpp', '.cc': 'cpp',
  '.cxx': 'cpp', '.hpp': 'cpp', '.go': 'go', '.rs': 'rust', '.rb': 'ruby', '.php': 'php',
  '.sql': 'sql', '.graphql': 'graphql', '.gql': 'graphql', '.xml': 'xml', '.html': 'html',
  '.htm': 'html', '.css': 'css', '.scss': 'scss', '.md': 'markdown', '.markdown': 'markdown',
  '.sh': 'shell', '.toml': 'toml', '.ini': 'ini', '.properties': 'properties', '.csv': 'csv', '.tsv': 'tsv',
  '.proto': 'protobuf', '.avsc': 'avro', '.thrift': 'thrift', '.json5': 'json5', '.jsonc': 'jsonc',
  '.jsonl': 'jsonl', '.ndjson': 'jsonl', '.har': 'har', '.xq': 'xquery', '.xquery': 'xquery',
  '.xsl': 'xslt', '.xslt': 'xslt', '.xsd': 'xsd', '.svg': 'xml', '.xhtml': 'xml', '.rss': 'xml',
  '.atom': 'xml', '.wsdl': 'xml', '.wadl': 'xml', '.fo': 'xml', '.rdf': 'xml', '.owl': 'xml'
}

export function languageForPath(path: string): TokenizerKey {
  const file = path.split('/').pop() || path
  if (file.toLowerCase() === 'dockerfile') return 'dockerfile'
  const extension = path.slice(path.lastIndexOf('.')).toLowerCase()
  return EXTENSIONS[extension] || 'plain'
}
