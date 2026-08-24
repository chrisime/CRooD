---
status: accepted
date: 2026-08-24
decision-makers: Chrisime (repo owner)
consulted: n/a
informed: n/a
---

# Use jOOQ native generators on jOOQ 3.18 and keep only a thin optimistic-lock Java override

## Context and Problem Statement

The library shipped its own code generators (`DomainGenerator`, `KDomainGenerator`) that wrapped jOOQ's Java/Kotlin generators to add CRooD-specific domain behaviour: non-null Kotlin types for NOT NULL columns, the `IdentifiableDomain` interface, `xxxDomain` naming/package layout, validation annotations, and a Java secondary constructor with `@ConstructorProperties` that omits optimistic-lock (`version`/timestamp) columns. jOOQ 3.18 introduced native generator features that overlap heavily with CRooD's custom generators, raising the question of whether the custom Kotlin generator is still needed.

## Decision Drivers

- jOOQ 3.18 ships a native Kotlin generator (`pojosAsKotlinDataClasses`, `kotlinNotNullPojoAttributes`) that covers most of CRooD's custom Kotlin generator output.
- jOOQ 3.18 also ships `constructorPropertiesAnnotationOnPojos` and `immutablePojos` for the Java path.
- Avoiding maintained custom generator code when upstream jOOQ delivers the same result.
- Preserving CRooD's documented domain contract (`IdentifiableDomain`, `xxxDomain` naming) for downstream consumers.

## Considered Options

- Keep CRooD's `DomainGenerator`/`KDomainGenerator` as-is.
- Remove CRooD's generators and use jOOQ 3.18 native generators + the existing `DomainGeneratorStrategy`.
- Remove `KDomainGenerator` and slim `DomainGenerator` to a thin `JavaGenerator` override that keeps only the optimistic-lock constructor exclusion.

## Decision Outcome

Chosen option: Remove `KDomainGenerator` and slim `DomainGenerator` to a thin `JavaGenerator` override, relying on jOOQ 3.18 native generators plus the existing `DomainGeneratorStrategy`.

- The Kotlin path is fully covered by jOOQ 3.18 native `KotlinGenerator` with `pojosAsKotlinDataClasses` + `kotlinNotNullPojoAttributes` + `DomainGeneratorStrategy`.
- The Java `DomainGenerator` becomes a thin override keeping only the optimistic-lock constructor exclusion (the one behaviour jOOQ does not provide natively).
- `DomainGeneratorStrategy` is retained; it supplies the library-contract surface (`IdentifiableDomain`, `xxxDomain` naming/package) that jOOQ does not provide on its own.

### Consequences

- Good: the maintained Kotlin generator duplicate is gone; jOOQ 3.18 native produces equivalent non-null data classes.
- Good: the strategy still supplies the domain contract.
- Good: the Java path keeps its optimistic-lock constructor exclusion (version/timestamp set to null, database-managed).
- Bad: API-visible change for consumers who referenced `KDomainGenerator`.
- Bad: the optimistic-lock exclusion now lives in the thin Java override, not a jOOQ default.

### Confirmation

Verified empirically by generating the same representative `abcd` schema with jOOQ 3.18 (`XMLDatabase` + `GenerationTool`) and diffing:
- jOOQ-native `KotlinGenerator` + strategy + `kotlinNotNullPojoAttributes` produced an `AbcdDomain` data class behaviourally identical to the former `KDomainGenerator` output (fields, non-null types, validation annotations, `IdentifiableDomain`).
- jOOQ-native `JavaGenerator` + strategy + `constructorPropertiesAnnotationOnPojos` reproduced the `@ConstructorProperties` constructor; the thin `DomainGenerator` override keeps the optimistic-lock exclusion (`version` set to null).

## Pros and Cons of the Options

### Keep CRooD's generators

- Good, because no consumer change needed.
- Bad, because custom generator code duplicates jOOQ 3.18 built-in capabilities.

### Remove all CRooD generators, use jOOQ native only

- Good, because jOOQ 3.18 covers records/tables/POJOs/validation/non-null natively.
- Bad, because the optimistic-lock secondary-constructor exclusion would be lost unless kept.

### Drop `KDomainGenerator`, thin Java override

- Good, because it removes the Kotlin duplicate while preserving the only behaviour jOOQ does not provide: excluding DB-managed optimistic-lock columns from the secondary constructor.
- Bad, because consumers must switch from `KDomainGenerator` to `org.jooq.codegen.KotlinGenerator` + `kotlinNotNullPojoAttributes` + the strategy.

## More Information

See the generated-output comparison performed with jOOQ 3.18 `XMLDatabase`/`GenerationTool` during this change.