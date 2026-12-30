---
name: mra-standard
description: MRA repository-wide coding standard for Java services and the Angular UI. Use whenever designing, writing or reviewing classes anywhere in the repository. Covers naming (variables after their type), member ordering and visibility (modifiers, method location), class design (SOLID, inheritance depth, composition, DRY), Java architecture (hexagonal, DDD, proxy exception, feature contexts) and Java dependencies (Spring ecosystem first, Spring-managed versions, assessment of anything else). UI-specific rules live in the apps/ui/ mra-standard skill.
---

# MRA Standard

Rules that apply to every module in the repository (Java and TypeScript). The UI has additional rules in `apps/ui/.claude/skills/mra-standard`.

Read the reference for every category your change touches:

| Category | When | Reference |
| --- | --- | --- |
| Member ordering and visibility | Any class | [member-ordering.md](references/member-ordering.md) |
| Naming | Any variable, field or parameter | [naming.md](references/naming.md) |
| Class design | New classes, base classes, shared logic | [class-design.md](references/class-design.md) |
| Architecture (Java) | Java packages, layers, domain model, new services or contexts | [architecture.md](references/architecture.md) |
| Dependencies (Java, Spring Boot) | Adding, upgrading or reviewing Maven dependencies; choosing a library or tool | [dependencies.md](references/dependencies.md) |
