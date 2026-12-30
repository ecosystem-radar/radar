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

export interface NavIcon { viewBox: string; svg: string }

export const navIcons: Record<string, NavIcon> = {
  boxes: { viewBox: '0 0 16 16', svg: '<path fill="currentColor" stroke="none" d="M7.752.066a.5.5 0 0 1 .496 0l3.75 2.143a.5.5 0 0 1 .252.434v3.995l3.498 2A.5.5 0 0 1 16 9.07v4.286a.5.5 0 0 1-.252.434l-3.75 2.143a.5.5 0 0 1-.496 0l-3.502-2-3.502 2.001a.5.5 0 0 1-.496 0l-3.75-2.143A.5.5 0 0 1 0 13.357V9.071a.5.5 0 0 1 .252-.434L3.75 6.638V2.643a.5.5 0 0 1 .252-.434zM4.25 7.504 1.508 9.071l2.742 1.567 2.742-1.567zM7.5 9.933l-2.75 1.571v3.134l2.75-1.571zm1 3.134 2.75 1.571v-3.134L8.5 9.933zm.508-3.996 2.742 1.567 2.742-1.567-2.742-1.567zm2.242-2.433V3.504L8.5 5.076V8.21zM7.5 8.21V5.076L4.75 3.504v3.134zM5.258 2.643 8 4.21l2.742-1.567L8 1.076zM15 9.933l-2.75 1.571v3.134L15 13.067zM3.75 14.638v-3.134L1 9.933v3.134z"/>' },
  radar: { viewBox: '0 0 24 24', svg: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5.5"/><circle cx="12" cy="12" r="1.2"/><path d="M12 12l6.3-6.3"/><path d="M12 3a9 9 0 0 1 9 9"/>' },
  ai: { viewBox: '0 0 24 24', svg: '<path d="M12 3l1.7 4.8L18.5 9.5l-4.8 1.7L12 16l-1.7-4.8L5.5 9.5l4.8-1.7z"/><path d="M18.5 15.5l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z"/>' },
  mcp: { viewBox: '0 0 24 24', svg: '<circle cx="5" cy="12" r="2"/><circle cx="19" cy="6" r="2"/><circle cx="19" cy="18" r="2"/><path d="M7 11.2l10-4.4M7 12.8l10 4.4"/>' },
  'save-floppy': { viewBox: '0 0 64 64', svg: '<rect x="0" y="0" width="64" height="64" rx="0" fill="#000000" stroke="none"/><rect x="10" y="0" width="44" height="25" rx="0" fill="#ffffff" stroke="none"/><rect x="38" y="1" width="10" height="21" rx="0" fill="#000000" stroke="none"/><rect x="10" y="33" width="44" height="28" rx="0" fill="#e5a46a" stroke="none"/><rect x="18" y="41" width="28" height="3" rx="0" fill="#000000" stroke="none"/><rect x="18" y="48" width="28" height="3" rx="0" fill="#000000" stroke="none"/>' },
  cube: { viewBox: '0 0 24 24', svg: '<path d="M12 3l8 4.5v9L12 21l-8-4.5v-9L12 3z"/><path d="M4 7.5l8 4.5 8-4.5M12 12v9"/>' },
  'test-step': { viewBox: '0 0 24 24', svg: '<circle cx="4.5" cy="6" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19.5" cy="18" r="2"/><path d="M6 7.2l4.3 3.3M13.7 13.2l4.3 3.3"/>' },
  // Lucide circle-chevron-right (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'circle-chevron-right': { viewBox: '0 0 24 24', svg: '<circle cx="12" cy="12" r="10"/><path d="m10 8 4 4-4 4"/>' },
  // Lucide folder-code (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'folder-code': { viewBox: '0 0 24 24', svg: '<path d="M10 10.5 8 13l2 2.5"/><path d="m14 10.5 2 2.5-2 2.5"/><path d="M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2z"/>' },
  // Lucide chevron-right (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'chevron-right': { viewBox: '0 0 24 24', svg: '<path d="m9 18 6-6-6-6"/>' },
  // Lucide boxes-linked (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'boxes-linked': { viewBox: '0 0 24 24', svg: '<path d="M14 6h2a2 2 0 0 1 2 2v5"/><path d="M14.21 15.202 18 17.4V22"/><path d="M14.796 14.611A1.6 1.6 0 0 0 14 15.995v3.013a1.6 1.6 0 0 0 .797 1.384l2.4 1.392a1.6 1.6 0 0 0 1.606 0l2.4-1.392A1.6 1.6 0 0 0 22 19.008v-3.013a1.6 1.6 0 0 0-.796-1.384l-2.4-1.394a1.6 1.6 0 0 0-1.514-.051z"/><path d="m18 17.4 3.79-2.198"/><path d="M2.21 4.202 6 6.4V16a2 2 0 0 0 2 2h2"/><path d="M2.796 3.611A1.6 1.6 0 0 0 2 4.995v3.013a1.6 1.6 0 0 0 .797 1.384l2.4 1.392a1.6 1.6 0 0 0 1.606 0l2.4-1.392A1.6 1.6 0 0 0 10 8.008V4.995a1.6 1.6 0 0 0-.796-1.384l-2.4-1.394a1.6 1.6 0 0 0-1.514-.052z"/><path d="m6 6.4 3.79-2.198"/>' },
  docker: { viewBox: '0 0 24 24', svg: '<path fill="currentColor" stroke="none" d="M2.2 12.1h13.5c.7 0 1.2.5 1.2 1.2 0 3.5-2.8 6.3-6.3 6.3h-1.1C5 19.6 2.2 16.8 2.2 13.3z"/><path fill="currentColor" stroke="none" d="M16.6 14.1c1.2.1 2.2.8 2.8 1.9-.9.3-1.8.2-2.5-.1-.2-.6-.3-1.2-.3-1.8z"/><path fill="currentColor" stroke="none" d="M16.6 12.8c1.1-.8 2.4-.9 3.6-.3-.5 1.1-1.4 1.8-2.5 2"/><rect x="4.3" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="6.8" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="11.8" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="6.8" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="11.8" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="4.9" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/>' },
  article: { viewBox: '0 0 24 24', svg: '<path d="M6 3h9l3 3v15H6z"/><path d="M15 3v4h4M9 11h6M9 15h6M9 19h4"/>' },
  settings: { viewBox: '0 0 24 24', svg: '<circle cx="12" cy="12" r="3.2"/><path d="M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3.9a7.8 7.8 0 0 0-2.6-1.5L14.2 2h-4l-.3 2.5A7.8 7.8 0 0 0 7.3 6L5 5.1 3 8.5l2 1.6a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-.9a7.8 7.8 0 0 0 2.6 1.5l.3 2.5h4l.3-2.5a7.8 7.8 0 0 0 2.6-1.5l2.3.9 2-3.4z"/>' },
}
