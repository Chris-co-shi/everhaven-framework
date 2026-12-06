# EverHaven Framework — Repository Instructions

## Documentation ownership (persistent project rule)

1. **Root `README.md` = repository entrypoint.** Maintain the project mission, current maturity, architecture/module overview, documentation links, minimal build steps and license. Keep it concise, readable and visually consistent. Do not duplicate complete module API explanations or technical investigations here.
2. **Each module owns its `<module>/README.md`.** Put module responsibilities, publicly usable types, real source behavior, dependency/lifecycle boundaries, usage instructions, known limitations, official references, tests/evidence and pending decisions in the module README.
3. **Navigation is mandatory.** Whenever a module is added or renamed, update the root README's module index with a relative link to its module README; module docs should link back to the root README. Do not publish broken relative links.
4. **Source of truth is code plus evidence.** Distinguish source files from executable APIs, compilation from tests, tests from runtime integration, and runtime integration from production readiness. Never claim a build/test was run without actual results.
5. **Docs change with behavior.** When changing an API, default value, failure mode, dependency or module boundary, update the relevant module README in the same change. Remove old MOM terminology when verified, and do not silently rewrite historical conclusions as facts.

## Engineering boundary

- `everhaven-core` should be small and infrastructure independent. Do not add thread pools, virtual-thread executors, Spring-specific contexts, Web adapters, data access, or business models by default.
- Prefer JDK/native interfaces; introduce shared abstractions only after identifying real consumers, ownership and failure semantics.
- `everhaven-bom` declares Core and I18n versions without importing Spring Boot dependency management; however, its independent build and consumption are not yet validated, and it is not currently in the root Reactor modules. Keep the BOM README accurate.
- The active learning protocol (for study/verification work) lives in Notion: https://app.notion.com/p/412cd4dc1e9081b581aaf941c64eae17 . This file is a short repository-specific convention, not a copy or replacement of the protocol.
