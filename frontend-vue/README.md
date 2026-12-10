# Radar frontend (Vue)

Vue 3 + Vite + TypeScript + Vue Router implementation of the Radar control room.
The classic static frontend stays in `../frontend` and is served separately while
the Vue application is migrated page by page.

## Development

```bash
cd frontend-vue
pnpm install
pnpm dev
```

The dev server listens on http://localhost:8094 and proxies `/api`,
`/tests-api`, `/launcher-api`, `/orchestrator-api`, `/hub-api` and `/agent-api`
to the local backend stack.

## Production

```bash
pnpm build
```

The Docker image is a multi-stage Node build followed by nginx:

```bash
cd docker
docker compose build radar_frontend_vue
docker compose up -d radar_frontend_vue
```

The Vue frontend is available at http://localhost:8094, the classic frontend
remains at http://localhost:8092.

## Structure

```text
src/
  components/    AppShell, Sidebar, Topbar, ProjectTree, SourceEditor, icons
  views/         routed pages
  api/           fetch client, auth store, typed catalog calls
  router/        Vue Router routes and page metadata
  styles/        design tokens, shared controls and page-specific styles
```

All pages share one layout and one navigation definition. Feature, plan,
ecosystem and resource views reuse the project tree and source editor instead of
copying their own shell.
