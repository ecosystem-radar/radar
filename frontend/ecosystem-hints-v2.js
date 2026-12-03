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

(() => {
  'use strict';

  class EcosystemAutocomplete {
    constructor() {
      this.units = [];
    }

    async load() {
      try {
        const response = await fetch('/launcher-api/api/units', { cache: 'no-store', headers: { Accept: 'application/json' } });
        if (!response.ok) return;
        const units = await response.json();
        this.units = Array.isArray(units) ? units.filter((unit) => unit.example) : [];
      } catch (error) {
        this.units = [];
      }
    }

    hint(cm) {
      if (!this.units.length) return null;
      const cursor = cm.getCursor();
      const line = cm.getLine(cursor.line);
      const indent = (line.match(/^\s*/) || [''])[0];
      const insideArray = this.isTopLevelArray(cm);
      const token = cm.getTokenAt(cursor);
      const structural = /[[\]{}":,]/.test(line.trim());
      const from = !structural && line.trim() && token && token.type ? token.start : cursor.ch;
      const values = this.units.map((unit) => {
        if (insideArray) {
          const prefix = line.trim() ? `\n${indent}` : '';
          return {
            text: prefix + this.indentTemplate(unit.example.trim(), indent),
            displayText: this.display(unit),
            className: 'unit-template-completion',
          };
        }
        const insertion = this.groupInsertion(cm, unit);
        return {
          text: insertion.text,
          displayText: this.display(unit),
          className: 'unit-template-completion',
        };
      });
      if (insideArray) {
        return {
          list: values,
          from: CodeMirror.Pos(cursor.line, from),
          to: cursor,
        };
      }
      const insertion = this.groupInsertion(cm, this.units[0]);
      return {
        list: values,
        from: insertion.from,
        to: insertion.to,
      };
    }

    display(unit) {
      return unit.description ? `${unit.type} — ${unit.description}` : unit.type;
    }

    indentTemplate(template, indent) {
      return template.split('\n').map((line, index) => index === 0 ? line : indent + line).join('\n');
    }

    groupInsertion(cm, unit) {
      const value = cm.getValue();
      const open = value.indexOf('{');
      const base = `${unit.type}s`;
      const keys = this.rootKeys(value);
      let name = base;
      for (let index = 1; keys.includes(name); index++) name = `${base}_${index}`;
      const nameMatch = /(^|\n)([ \t]*)"name"\s*:\s*"[^"]*"([ \t]*)(,?)/.exec(value);
      const templateLines = unit.example.trim().split('\n');
      if (nameMatch) {
        const nameEnd = nameMatch.index + nameMatch[0].length;
        const indent = nameMatch[2] || '';
        const comma = nameMatch[4] === ',';
        const after = value.slice(nameEnd).trimStart();
        const hasFollowing = !after.startsWith('}') && after !== '';
        const block = templateLines.map((line) => `${indent}  ${line}`).join('\n');
        const text = `${comma ? '' : ','}\n${indent}"${name}": [\n${block}\n${indent}]${hasFollowing ? ',' : ''}`;
        return {
          text,
          from: cm.posFromIndex(nameEnd),
          to: cm.posFromIndex(nameEnd),
        };
      }
      const block = templateLines.map((line) => `    ${line}`).join('\n');
      const hasContent = open >= 0 && value.slice(open + 1).trim() !== ''
              && !value.slice(open + 1).trim().startsWith('}');
      if (open < 0) {
        const text = `{\n  "${name}": [\n${block}\n  ]\n}\n`;
        return { text, from: cm.getCursor(), to: cm.getCursor() };
      }
      const text = `\n  "${name}": [\n${block}\n  ]${hasContent ? ',' : ''}\n`;
      const position = cm.posFromIndex(open + 1);
      return { text, from: position, to: position };
    }

    rootKeys(value) {
      try {
        const parsed = JSON.parse(value);
        return parsed && typeof parsed === 'object' ? Object.keys(parsed) : [];
      } catch (error) {
        return [...value.matchAll(/(?:^|[,{])\s*"([^"]+)"\s*:/g)].map((match) => match[1]);
      }
    }

    isInsideString(cm) {
      const cursor = cm.getCursor();
      const before = cm.getValue().slice(0, cm.indexFromPos(cursor));
      let quote = false;
      let escaped = false;
      for (const char of before) {
        if (quote) {
          if (escaped) escaped = false;
          else if (char === '\\') escaped = true;
          else if (char === '"') quote = false;
        } else if (char === '"') {
          quote = true;
        }
      }
      return quote;
    }

    isTopLevelArray(cm) {
      const cursor = cm.getCursor();
      const before = cm.getValue().slice(0, cm.indexFromPos(cursor));
      const stack = [];
      let quote = false;
      let escaped = false;
      for (const char of before) {
        if (quote) {
          if (escaped) escaped = false;
          else if (char === '\\') escaped = true;
          else if (char === '"') quote = false;
          continue;
        }
        if (char === '"') quote = true;
        else if (char === '{' || char === '[') stack.push(char);
        else if (char === '}' || char === ']') stack.pop();
      }
      return stack.length === 2 && stack[0] === '{' && stack[1] === '[';
    }
  }

  window.RadarEcosystemHints = new EcosystemAutocomplete();
})();
