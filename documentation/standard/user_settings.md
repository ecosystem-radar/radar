# User settings and personalization

`UserSettings` is the single per-user personalization object. It is stored in
the `user_settings` table and is one-to-one with the logged-in user through
`user_id` (`ON DELETE CASCADE`).

Personalization is modelled with typed Java fields, model classes and DTOs.
Each concern gets its own field on `UserSettings`; it is not an arbitrary JSON
document. A field may still be persisted as JSONB when its value is naturally
nested. The current `foldingSettings` field is persisted in the
`folding_settings` JSONB column and is described by the typed
`FoldingSettings` and `FoldingProjectTreeSettings` classes. The current
`selectedFiles` field is persisted in the `selected_files` JSONB column and is
described by the typed `SelectedFileSettings` class.

The authenticated API is:

```text
GET /api/user-settings
PUT /api/user-settings
PATCH /api/user-settings/layout
```

The request and response body is typed:

```json
{
  "foldingSettings": {
    "projectTree": {
      "<projectId>": {
        "<branchId>": {
          "expanded": ["ecosystems", "tests/features"]
        }
      }
    }
  },
  "selectedFiles": {
    "projectFiles": {
      "<projectId>": {
        "<branchId>": "tests/features/example.rfl"
      }
    }
  },
  "branchPinned": false,
  "sidebarWidth": 236,
  "planPanelHeight": 340,
  "planPanelOpen": false
}
```

`expanded` contains project-root-relative folder paths that are open in the
project tree. Folders not listed are collapsed. The setting is scoped by both
project id and branch id, so each branch keeps its own fold state.
`selectedFiles` remembers the project-relative file path selected in the editor
for each project and branch. Returning to the project opens that file in the
editor; the explicit project-overview link shows the project tree with the
remembered file expanded, scrolled into view and highlighted.

`branchPinned`, `sidebarWidth`, `planPanelHeight` and `planPanelOpen` are global
workspace layout preferences shared by all projects. `PATCH
/api/user-settings/layout` updates only the provided layout fields; the full
`PUT` preserves omitted layout fields. The run-status panel restores the user's
expanded/collapsed preference, while starting a plan opens it automatically.

## Extension rules

- Add a new typed field and supporting model/DTO classes for each new
  personalization concern; do not add a free-form JSON bag.
- Expose only the fields declared in the DTO; validate keys, values and limits
  in the service.
- Use JSONB only when a typed field needs a nested structure (as with
  `foldingSettings`); simple values should be ordinary columns.
- Treat settings as optional: a user's first read returns the default empty
  folding and selected-file settings and the default layout values.
- Do not store secrets in user settings; credentials belong in their dedicated
  secure storage.

## Cleanup rules

Deleting data that can be referenced by personalization must remove its entries
for every user:

- `ProjectService.delete` calls `UserSettingsService.removeProject(projectId)`;
- `ProjectBranchService.removeBranch` calls
  `UserSettingsService.removeBranch(projectId, branchId)`;
- deleting a user cascades to `user_settings` through the database foreign key.

Both `foldingSettings` and `selectedFiles` entries are removed for deleted
projects and branches. Keep these cleanup hooks in sync when new project- or
branch-scoped typed fields are added.
