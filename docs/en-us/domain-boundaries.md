# Domain dependency boundaries

[Português (Brasil)](../domain-boundaries.md) | **English (US)**

## Rule

A class in a `domain` package may depend only on:

- Classes in its own domain, including subpackages.
- Shared module contracts and types under `com.jvond.simubank.shared..`, following the project's explicit exception.
- Types under `java..`, including `Optional`, collections, enums, and date/time types.
- Reactive types under `reactor..` and `org.reactivestreams..`.

Dependencies on `features`, `adapters`, `configs`, `background`, Spring, persistence libraries, serialization libraries, or other domains' internal classes are prohibited. Allowing shared does not allow arbitrary application packages.

Existing shared packages are preserved. They do not need to move into a `domain` subpackage for a port to extend `BaseRepository`.

## Automated verification

`DomainArchitectureTest` in `application` uses ArchUnit to import production classes on the classpath under `com.jvond.simubank` and applies the rule to all `..domain..` packages. Test classes are excluded from this scan.

Verification considers bytecode dependencies, not only method calls or import text: fields, signatures, inheritance, generic types, annotations, and declared exceptions are examined. A test requires the scan to find domain classes, preventing an empty pass.

Tests of the rule itself use isolated fixtures to prove that:

- Java, `Optional`, reactive types, shared, and same-domain classes are accepted.
- Fields, calls, inheritance, and generics using external types are rejected.
- Spring annotations and exceptions declared outside the domain are rejected.
- Direct references to another module's internal domain are rejected.

ArchUnit is a test-only dependency of `application`, not a production domain dependency. New modules must be included in the application's dependencies to participate in the checked classpath, just like existing modules.

This is a static check of compiled dependencies. It does not inspect class names stored in strings or calls resolved exclusively through runtime reflection.

## Typed user operations

`User.requireStatus` accepts `UserOperation`, without strings or status lists at call sites. The enum groups each operation with its allowed states: `UPDATE_PROFILE`, `ACTIVATE`, `BLOCK`, `UNBLOCK`, `DEACTIVATE`, `SCHEDULE_DELETION`, and `CANCEL_DELETION`.

The aggregate checks `operation.isAllowedFor(status)` and signals `InvalidUserStateException` when the transition is not allowed. Scheduling deletion uses the same validation. This governs user states; permissions of the actor requesting an operation remain the responsibility of future authorization.

## Run

From the repository root, using Java 21:

```powershell
.\mvnw.cmd clean verify
```

To run only architecture tests while compiling the required modules:

```powershell
.\mvnw.cmd -pl application -am test -Dtest=DomainArchitectureTest -Dsurefire.failIfNoSpecifiedTests=false
```

Reference: [ArchUnit user guide](https://www.archunit.org/userguide/html/000_Index.html).
