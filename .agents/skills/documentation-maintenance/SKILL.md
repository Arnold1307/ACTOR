---
name: actor-documentation-maintenance
description: Use when updating or reviewing ACTOR architecture, setup, security, agent, or local-demo documentation.
---

# ACTOR documentation maintenance

Read [the engineering guide](../../../docs/engineering-guide.md), [GEMINI.md](../../../GEMINI.md), and the affected canonical documents in [`.claude/docs/`](../../../.claude/docs/). Follow the root [AGENTS.md](../../../AGENTS.md).

## Workflow

1. Verify each claim against the relevant frontend/backend source, configuration, migration, or current test.
2. Treat `.claude/docs/` as canonical. If those documents change, run `scripts/sync-agent-docs.ps1` to refresh `.agents/docs/`; never edit only the mirror.
3. Keep setup commands, security boundaries, feature status, and demo credentials aligned with their source files.
4. Avoid including real secrets. Keep local-only demo values explicitly labeled.
5. Check Markdown links, inspect `git diff`, and run the narrowest relevant project validation.

