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
  // Lucide tag (ISC); see public/icons/LICENSE-LUCIDE.txt.
  tag: { viewBox: '0 0 24 24', svg: '<path d="M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z"/><circle cx="7.5" cy="7.5" r=".5" fill="currentColor"/>' },
  // Lucide shapes (ISC); see public/icons/LICENSE-LUCIDE.txt.
  shapes: { viewBox: '0 0 24 24', svg: '<path d="M8.3 10a.7.7 0 0 1-.626-1.079L11.4 3a.7.7 0 0 1 1.198-.043L16.3 8.9a.7.7 0 0 1-.572 1.1Z"/><rect x="3" y="14" width="7" height="7" rx="1"/><circle cx="17.5" cy="17.5" r="3.5"/>' },
  // Lucide blocks (ISC); see public/icons/LICENSE-LUCIDE.txt.
  blocks: { viewBox: '0 0 24 24', svg: '<path d="M10 22V7a1 1 0 0 0-1-1H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5a1 1 0 0 0-1-1H2"/><rect x="14" y="2" width="8" height="8" rx="1"/>' },
  // Lucide heart-pulse (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'heart-pulse': { viewBox: '0 0 24 24', svg: '<path d="M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5"/><path d="M3.22 13H9.5l.5-1 2 4.5 2-7 1.5 3.5h5.27"/>' },
  // Lucide component (ISC); see public/icons/LICENSE-LUCIDE.txt.
  component: { viewBox: '0 0 24 24', svg: '<path d="M15.536 11.293a1 1 0 0 0 0 1.414l2.376 2.377a1 1 0 0 0 1.414 0l2.377-2.377a1 1 0 0 0 0-1.414l-2.377-2.377a1 1 0 0 0-1.414 0z"/><path d="M2.297 11.293a1 1 0 0 0 0 1.414l2.377 2.377a1 1 0 0 0 1.414 0l2.377-2.377a1 1 0 0 0 0-1.414L6.088 8.916a1 1 0 0 0-1.414 0z"/><path d="M8.916 17.912a1 1 0 0 0 0 1.415l2.377 2.376a1 1 0 0 0 1.414 0l2.377-2.376a1 1 0 0 0 0-1.415l-2.377-2.376a1 1 0 0 0-1.414 0z"/><path d="M8.916 4.674a1 1 0 0 0 0 1.414l2.377 2.376a1 1 0 0 0 1.414 0l2.377-2.376a1 1 0 0 0 0-1.414l-2.377-2.377a1 1 0 0 0-1.414 0z"/>' },
  // Lucide layers (ISC); see public/icons/LICENSE-LUCIDE.txt.
  layers: { viewBox: '0 0 24 24', svg: '<path d="M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z"/><path d="M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12"/><path d="M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17"/>' },
  // Lucide library (ISC); see public/icons/LICENSE-LUCIDE.txt.
  library: { viewBox: '0 0 24 24', svg: '<path d="m16 6 4 14"/><path d="M12 6v14"/><path d="M8 8v12"/><path d="M4 4v16"/>' },
  // Lucide scale (ISC); see public/icons/LICENSE-LUCIDE.txt.
  scale: { viewBox: '0 0 24 24', svg: '<path d="M12 3v18"/><path d="m19 8 3 8a5 5 0 0 1-6 0zV7"/><path d="M3 7h1a17 17 0 0 0 8-2 17 17 0 0 0 8 2h1"/><path d="m5 8 3 8a5 5 0 0 1-6 0zV7"/><path d="M7 21h10"/>' },
  // Lucide plug (ISC); see public/icons/LICENSE-LUCIDE.txt.
  plug: { viewBox: '0 0 24 24', svg: '<path d="M12 22v-5"/><path d="M15 8V2"/><path d="M17 8a1 1 0 0 1 1 1v4a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1z"/><path d="M9 8V2"/>' },
  // Lucide circle-play (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'circle-play': { viewBox: '0 0 24 24', svg: '<path d="M9 9.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997A1 1 0 0 1 9 14.996z"/><circle cx="12" cy="12" r="10"/>' },
  // Lucide package (ISC); see public/icons/LICENSE-LUCIDE.txt.
  package: { viewBox: '0 0 24 24', svg: '<path d="M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z"/><path d="M12 22V12"/><polyline points="3.29 7 12 12 20.71 7"/><path d="m7.5 4.27 9 5.15"/>' },
  // Lucide file-text (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'file-text': { viewBox: '0 0 24 24', svg: '<path d="M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z"/><path d="M14 2v5a1 1 0 0 0 1 1h5"/><path d="M10 9H8"/><path d="M16 13H8"/><path d="M16 17H8"/>' },
  // Lucide activity (ISC); see public/icons/LICENSE-LUCIDE.txt.
  activity: { viewBox: '0 0 24 24', svg: '<path d="M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2"/>' },
  // Lucide image (ISC); see public/icons/LICENSE-LUCIDE.txt.
  image: { viewBox: '0 0 24 24', svg: '<rect width="18" height="18" x="3" y="3" rx="2" ry="2"/><circle cx="9" cy="9" r="2"/><path d="m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21"/>' },
  // Lucide hash (ISC); see public/icons/LICENSE-LUCIDE.txt.
  hash: { viewBox: '0 0 24 24', svg: '<line x1="4" x2="20" y1="9" y2="9"/><line x1="4" x2="20" y1="15" y2="15"/><line x1="10" x2="8" y1="3" y2="21"/><line x1="16" x2="14" y1="3" y2="21"/>' },
  // Lucide images (ISC); see public/icons/LICENSE-LUCIDE.txt.
  images: { viewBox: '0 0 24 24', svg: '<path d="m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16"/><path d="M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2"/><circle cx="13" cy="7" r="1" fill="currentColor"/><rect x="8" y="2" width="14" height="14" rx="2"/>' },
  // Lucide code-xml (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'code-xml': { viewBox: '0 0 24 24', svg: '<path d="m18 16 4-4-4-4"/><path d="m6 8-4 4 4 4"/><path d="m14.5 4-5 16"/>' },
  // Lucide container (ISC); see public/icons/LICENSE-LUCIDE.txt.
  container: { viewBox: '0 0 24 24', svg: '<path d="M22 7.7c0-.6-.4-1.2-.8-1.5l-6.3-3.9a1.72 1.72 0 0 0-1.7 0l-10.3 6c-.5.2-.9.8-.9 1.4v6.6c0 .5.4 1.2.8 1.5l6.3 3.9a1.72 1.72 0 0 0 1.7 0l10.3-6c.5-.3.9-1 .9-1.5Z"/><path d="M10 21.9V14L2.1 9.1"/><path d="m10 14 11.9-6.9"/><path d="M14 19.8v-8.1"/><path d="M18 17.5V9.4"/>' },
  // Lucide external-link (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'external-link': { viewBox: '0 0 24 24', svg: '<path d="M15 3h6v6"/><path d="M10 14 21 3"/><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/>' },
  // Lucide sliders-horizontal (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'sliders-horizontal': { viewBox: '0 0 24 24', svg: '<path d="M10 5H3"/><path d="M12 19H3"/><path d="M14 3v4"/><path d="M16 17v4"/><path d="M21 12h-9"/><path d="M21 19h-5"/><path d="M21 5h-7"/><path d="M8 10v4"/><path d="M8 12H3"/>' },
  // Lucide boxes-linked (ISC); see public/icons/LICENSE-LUCIDE.txt.
  'boxes-linked': { viewBox: '0 0 24 24', svg: '<path d="M14 6h2a2 2 0 0 1 2 2v5"/><path d="M14.21 15.202 18 17.4V22"/><path d="M14.796 14.611A1.6 1.6 0 0 0 14 15.995v3.013a1.6 1.6 0 0 0 .797 1.384l2.4 1.392a1.6 1.6 0 0 0 1.606 0l2.4-1.392A1.6 1.6 0 0 0 22 19.008v-3.013a1.6 1.6 0 0 0-.796-1.384l-2.4-1.394a1.6 1.6 0 0 0-1.514-.051z"/><path d="m18 17.4 3.79-2.198"/><path d="M2.21 4.202 6 6.4V16a2 2 0 0 0 2 2h2"/><path d="M2.796 3.611A1.6 1.6 0 0 0 2 4.995v3.013a1.6 1.6 0 0 0 .797 1.384l2.4 1.392a1.6 1.6 0 0 0 1.606 0l2.4-1.392A1.6 1.6 0 0 0 10 8.008V4.995a1.6 1.6 0 0 0-.796-1.384l-2.4-1.394a1.6 1.6 0 0 0-1.514-.052z"/><path d="m6 6.4 3.79-2.198"/>' },
  docker: { viewBox: '0 0 24 24', svg: '<path fill="currentColor" stroke="none" d="M2.2 12.1h13.5c.7 0 1.2.5 1.2 1.2 0 3.5-2.8 6.3-6.3 6.3h-1.1C5 19.6 2.2 16.8 2.2 13.3z"/><path fill="currentColor" stroke="none" d="M16.6 14.1c1.2.1 2.2.8 2.8 1.9-.9.3-1.8.2-2.5-.1-.2-.6-.3-1.2-.3-1.8z"/><path fill="currentColor" stroke="none" d="M16.6 12.8c1.1-.8 2.4-.9 3.6-.3-.5 1.1-1.4 1.8-2.5 2"/><rect x="4.3" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="6.8" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="11.8" y="9.7" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="6.8" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="11.8" y="7.3" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/><rect x="9.3" y="4.9" width="2.1" height="2.1" rx=".25" fill="currentColor" stroke="none"/>' },
  article: { viewBox: '0 0 24 24', svg: '<path d="M6 3h9l3 3v15H6z"/><path d="M15 3v4h4M9 11h6M9 15h6M9 19h4"/>' },
  settings: { viewBox: '0 0 24 24', svg: '<circle cx="12" cy="12" r="3.2"/><path d="M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3.9a7.8 7.8 0 0 0-2.6-1.5L14.2 2h-4l-.3 2.5A7.8 7.8 0 0 0 7.3 6L5 5.1 3 8.5l2 1.6a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-.9a7.8 7.8 0 0 0 2.6 1.5l.3 2.5h4l.3-2.5a7.8 7.8 0 0 0 2.6-1.5l2.3.9 2-3.4z"/>' },
}
