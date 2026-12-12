# Radar Python CLI

The Python CLI is published as a standard Python package, so it installs on
macOS, Windows and Linux without a compiler or repository checkout.

## Install

Recommended for a command-line tool:

```bash
pipx ensurepath
exec "$SHELL"
pipx install radar-cli
radar --version
```

Or with the standard Python installer:

```bash
python -m pip install --user radar-cli
radar --version
```

On Windows:

```powershell
py -m pip install --user radar-cli
radar --version
```

The package uses only the Python standard library, so there are no runtime
dependencies.

## Install a specific release

Every GitHub Release also contains the exact `.whl` and `.tar.gz` files:

```bash
pipx install https://github.com/rikard-berg/ecosystem-radar/releases/download/v0.0.6/radar_cli-0.0.6-py3-none-any.whl
```

Replace `0.0.6` with the version you want.

## Release notes

Every GitHub Release includes the exact `radar-cli` wheel and sdist, plus the
`pipx ensurepath` installation steps and the released version.

## Usage

```bash
radar ecosystem ls
radar ecosystem start radar-http
radar plan run radar/radar-full-testing.yaml
radar --help
radar --version
```

## Publication setup

`.github/workflows/python-cli.yml` runs after **Release runner** succeeds. It
builds the wheel and sdist with the release version, attaches both to the GitHub
Release, and publishes the wheel to PyPI.

PyPI uses **Trusted Publishing**, so no `PYPI_API_TOKEN` secret is required.
Configure this pending publisher on PyPI once:

```text
Project name: radar-cli
Owner:        rikard-berg
Repository:   ecosystem-radar
Workflow:     python-cli.yml
Environment:  pypi
```

PyPI project page:

```text
https://pypi.org/manage/project/radar-cli/settings/publishing/
```

If you prefer an API token instead, add a repository secret named
`PYPI_API_TOKEN` and pass it to the publish action as `password`.

The workflow runs only after a successful **Release runner** workflow, so a
failed release cannot publish a broken CLI package.
