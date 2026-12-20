# Radar project structure

Status: published standard, version 1.0.

Every radar project uses the same skeleton. The `required` folders are part of it — create them even
when they are empty. Inside them, you decide how everything is organised.

Radar files live under a fixed `radar/` folder in the repository. Application source code can live
next to it at the repository root. The `radar/` folder is hidden from the Radar UI and never appears
in file references or entity IDs; for example, a feature stored at
`radar/tests/features/payments/checkout.rfl` has the public path `/tests/features/payments/checkout.rfl`.

```text
my-project/
├── radar/                          # required — fixed content root for Radar files
│   ├── ecosystems/                 # required — radar looks here for environments
│   │   ├── definitions/            # required — any folders; *.json ecosystem files (may be empty)
│   │   │   └── hello-world-ecosystem.json
│   │   └── resources/              # required — shared by all ecosystems; any folders/files (may be empty)
│   │       └── http/hello.json
│   └── tests/                      # required — scenarios and their data
│       ├── features/               # required — any folders; *.rfl files (may be empty)
│       │   └── showcase/hello-world.rfl
│       ├── plans/                  # required — any folders; *.yaml files (may be empty)
│       │   └── showcase/simple-plan-one-feature-only.yaml
│       └── resources/              # required — any folders; files used by steps (may be empty)
│           └── showcase/http/hello-parameters.json
├── README.md                       # optional
└── ...                             # optional application source code
```

## What is fixed, and what you can organise

| Fixed path | You organise inside |
| --- | --- |
| `radar/ecosystems/definitions/` | any folders; each ecosystem is one `.json` file with any name, e.g. `services/http.json` |
| `radar/ecosystems/resources/` | any folders and files shared by every ecosystem, e.g. `http/hello.json`, `config/app.yaml` |
| `radar/tests/features/` | any folders; each feature is one `.rfl` file with any name, e.g. `payments/checkout.rfl` |
| `radar/tests/plans/` | any folders; each plan is one `.yaml` file with any name, e.g. `payments/checkout.yaml` |
| `radar/tests/resources/` | any folders and files referenced by steps, e.g. `payments/http/create.json` |

You cannot rename the fixed folders (`radar`, `ecosystems`, `definitions`, `tests`, `features`, `plans`,
`resources`). Everything below them is yours: split by domain, service or team. Ecosystem definitions
may live in arbitrary subfolders under `radar/ecosystems/definitions/`; all ecosystems share one
`radar/ecosystems/resources/` root.

Feature and plan names are free: `tests/features/payments/checkout.rfl` and
`tests/features/users/profile.rfl` are both valid — only the fixed folder, the extension and the
relative reference in a plan matter.

References inside project files are project-relative paths beginning with `/`: ecosystem
`calls`/`mounts` use `/ecosystems/resources/...`, a plan's `feature:` uses `/tests/features/...`, and
step resources use `/tests/resources/...`. The `radar/` prefix is not part of those references.

The smallest useful project has one ecosystem and at least one feature; the plans and resources folders
can start empty.
