# CONTRIBUTING

The style rules and the approved architecture live in [CLAUDE.md](CLAUDE.md) (the file Claude CLI
reads in every session). Short version:

- Plain `for` loops and descriptive names; no clever chained streams.
- Few comments, in English, only for non-obvious decisions.
- Pure `domain` (no Spring, JDBC or Redis), enforced by ArchUnit.
- Before pushing: `mvn -q -B verify`, `npm run build` in `frontend/` and `./scripts/smoke-test.sh`.
