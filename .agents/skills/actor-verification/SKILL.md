---
name: actor-verification
description: Use this skill to perform end-to-end sanity verification of the ACTOR project, checking frontend build, backend compilation, and container status.
---

# ACTOR Full Verification Skill

Provides a single diagnostic runner that compiles the Spring Boot backend, typechecks and bundles the Electron frontend, and verifies infrastructure configuration.

## Verification Runner
Execute the combined verification script:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/actor-verification/scripts/verify-all.ps1
```
