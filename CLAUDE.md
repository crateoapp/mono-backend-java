# CLAUDE.md

@AGENTS.md

## Claude Code notes
- The product and architecture docs are in `../../docs/` (`crateo/docs`, outside this folder). Give Claude Code access in one of three ways: start it from the top-level `crateo/` folder, run `claude --add-dir ../../docs`, or add `{"permissions": {"additionalDirectories": ["../../docs/"]}}` to `.claude/settings.json`. Read the relevant doc section before planning a feature; don't load all of them for small changes.
- Before adding a dependency between modules, check the table in AGENTS.md ("May call these APIs"). If the change needs a new edge, stop and ask.
- When a task touches money, stock or invoice numbering, restate the relevant correctness rule in your plan and cover it with a test.
- Prefer small, reviewable changes: one module or one platform concern per change.
