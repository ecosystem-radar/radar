# Radar project structure

Status: published standard, version 1.0.

Every radar project uses the same skeleton. The `required` folders are part of it — create them even
when they are empty. Inside them, you decide how everything is organised.

```text
my-project/
├── ecosystems/                     # required — radar looks here for environments
│   ├── definitions/                # required — any folders; *.json ecosystem files (may be empty)
│   │   └── example.json
│   └── resources/                  # required — shared by all ecosystems; any folders/files (may be empty)
│       └── http/hello.json
├── tests/                          # required — scenarios and their data
│   ├── features/                   # required — any folders; *.rfl files (may be empty)
│   │   └── example/rest-api-answers-feature.rfl
│   ├── plans/                      # required — any folders; *.yaml files (may be empty)
│   │   └── example/example-full-cover-check.yaml
│   └── resources/                  # required — any folders; files used by steps (may be empty)
│       └── example/http/http-get-request-params.json
└── README.md                       # optional
```

## What is fixed, and what you can organise

| Fixed path | You organise inside |
| --- | --- |
| `ecosystems/definitions/` | any folders; each ecosystem is one `.json` file with any name, e.g. `services/http.json` |
| `ecosystems/resources/` | any folders and files shared by every ecosystem, e.g. `http/hello.json`, `config/app.yaml` |
| `tests/features/` | any folders; each feature is one `.rfl` file with any name, e.g. `payments/checkout.rfl` |
| `tests/plans/` | any folders; each plan is one `.yaml` file with any name, e.g. `payments/checkout.yaml` |
| `tests/resources/` | any folders and files referenced by steps, e.g. `payments/http/create.json` |

You cannot rename the fixed folders (`ecosystems`, `definitions`, `tests`, `features`, `plans`, `resources`).
Everything below them is yours: split by domain, service or team. Ecosystem definitions may live in
arbitrary subfolders under `ecosystems/definitions/`; all ecosystems share one `ecosystems/resources/` root.

Feature and plan names are free: `tests/features/payments/checkout.rfl` and
`tests/features/users/profile.rfl` are both valid — only the fixed folder, the extension and the
relative reference in a plan matter.

References inside project files are project-relative paths beginning with `/`: ecosystem
`calls`/`mounts` use `/ecosystems/resources/...`, a plan's `feature:` uses `/tests/features/...`, and
step resources use `/tests/resources/...`.

The smallest useful project has one ecosystem and at least one feature; the plans and resources folders
can start empty.

