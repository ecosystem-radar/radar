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

function escapeHtml(value: string) {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function safeHref(value: string) {
  const href = value.trim()
  return /^(https?:|mailto:|\/|#)/i.test(href) ? href : ''
}

function inlineMarkdown(value: string) {
  const code: string[] = []
  let text = value.replace(/`([^`]+)`/g, (_, snippet) => {
    code.push(snippet)
    return `\u0000${code.length - 1}\u0000`
  })
  text = text.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_, label, url) => {
    const href = safeHref(url)
    if (!href) return label
    if (/^https?:/i.test(href)) {
      return `<a href="${href}" target="_blank" rel="nofollow noopener noreferrer">${label}</a>`
    }
    return `<a href="${href}">${label}</a>`
  })
  text = text.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  text = text.replace(/\*([^*]+)\*/g, '<em>$1</em>')
  return text.replace(/\u0000(\d+)\u0000/g, (_, index) => `<code>${code[Number(index)]}</code>`)
}

function tableCells(line: string) {
  let value = line.trim()
  if (value.startsWith('|')) value = value.slice(1)
  if (value.endsWith('|')) value = value.slice(0, -1)
  return value.split('|').map((cell) => cell.trim())
}

function tableSeparator(line: string) {
  const cells = tableCells(line)
  return cells.length > 0 && cells.every((cell) => /^:?-{3,}:?$/.test(cell))
}

/** Renders the small Markdown subset used by project READMEs without allowing raw HTML. */
export function renderMarkdown(source: string): string {
  const text = String(source || '').replace(/\r\n?/g, '\n').replace(/<!--[\s\S]*?-->/g, '')
  const lines = text.split('\n')
  const out: string[] = []
  let paragraph: string[] = []
  let list: 'ul' | 'ol' | null = null
  let code: string[] | null = null

  const flushParagraph = () => {
    if (!paragraph.length) return
    out.push(`<p>${inlineMarkdown(paragraph.join(' '))}</p>`)
    paragraph = []
  }
  const closeList = () => {
    if (!list) return
    out.push(`</${list}>`)
    list = null
  }

  for (let index = 0; index < lines.length; index++) {
    const raw = lines[index]
    if (code) {
      if (/^\s*```/.test(raw)) {
        out.push(`<pre><code>${escapeHtml(code.join('\n'))}</code></pre>`)
        code = null
      } else {
        code.push(raw)
      }
      continue
    }
    if (/^\s*```/.test(raw)) {
      flushParagraph()
      closeList()
      code = []
      continue
    }
    if (!raw.trim()) {
      flushParagraph()
      closeList()
      continue
    }
    if (raw.includes('|') && lines[index + 1] && tableSeparator(lines[index + 1])) {
      flushParagraph()
      closeList()
      const header = tableCells(raw)
      out.push('<div class="md-table-wrap"><table><thead><tr>'
        + header.map((cell) => `<th>${inlineMarkdown(escapeHtml(cell))}</th>`).join('')
        + '</tr></thead><tbody>')
      index += 2
      while (index < lines.length && lines[index].includes('|') && lines[index].trim()) {
        const cells = tableCells(lines[index])
        out.push('<tr>'
          + cells.map((cell) => `<td>${inlineMarkdown(escapeHtml(cell))}</td>`).join('')
          + '</tr>')
        index++
      }
      out.push('</tbody></table></div>')
      index--
      continue
    }
    const heading = raw.match(/^(#{1,6})\s+(.+)$/)
    if (heading) {
      flushParagraph()
      closeList()
      const level = heading[1].length
      out.push(`<h${level}>${inlineMarkdown(escapeHtml(heading[2]))}</h${level}>`)
      continue
    }
    if (/^\s*([-*_])\1{2,}\s*$/.test(raw)) {
      flushParagraph()
      closeList()
      out.push('<hr>')
      continue
    }
    const unordered = raw.match(/^\s*[-*+]\s+(.+)$/)
    if (unordered) {
      flushParagraph()
      if (list !== 'ul') {
        closeList()
        out.push('<ul>')
        list = 'ul'
      }
      out.push(`<li>${inlineMarkdown(escapeHtml(unordered[1]))}</li>`)
      continue
    }
    const ordered = raw.match(/^\s*\d+[.)]\s+(.+)$/)
    if (ordered) {
      flushParagraph()
      if (list !== 'ol') {
        closeList()
        out.push('<ol>')
        list = 'ol'
      }
      out.push(`<li>${inlineMarkdown(escapeHtml(ordered[1]))}</li>`)
      continue
    }
    if (list && /^\s{2,}\S/.test(raw)) {
      const last = out.length - 1
      if (last >= 0 && out[last].startsWith('<li>')) {
        out[last] = out[last].replace(/<\/li>$/, ` ${inlineMarkdown(escapeHtml(raw.trim()))}</li>`)
        continue
      }
    }
    closeList()
    paragraph.push(escapeHtml(raw.trim()))
  }
  flushParagraph()
  closeList()
  if (code) out.push(`<pre><code>${escapeHtml(code.join('\n'))}</code></pre>`)
  return out.join('\n')
}
