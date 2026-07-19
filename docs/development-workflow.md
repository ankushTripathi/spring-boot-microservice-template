# Development Workflow

This guide covers day-to-day development in this repo: where the build lives, the commands
you'll run constantly, and how the shared Gradle conventions and static analysis tooling work so
you can move fast without fighting them.

## 1. Where the build lives

Everything is built from the `code/` directory. Run the Gradle wrapper from there:

```bash
cd code
./gradlew build
```

or target a single module from anywhere using its module path:

```bash
./gradlew :microservice:test
```

The root project is named `setup` (see `code/settings.gradle.kts`) and declares three modules:

| Module | Purpose |
| --- | --- |
| `microservice` | The actual Spring Boot application (packaged, runnable). |
| `common-library` | Shared code (utilities, resilience, JWT helpers, etc.) consumed by the microservice. |
| `common-test` | Shared test fixtures/dependencies (JUnit, AssertJ, Testcontainers, MockWebServer, JWT minting) exposed via `api` so a single `testImplementation(project(":common-test"))` line pulls in the whole test stack. |

There's also `buildSrc`, which isn't a module you build directly — it's Gradle's build-logic
project. It defines two **convention plugins** that every module applies with a single line:

```kotlin
plugins {
    id("library-conventions") // common-library, common-test
}
```

```kotlin
plugins {
    id("microservice-conventions") // microservice
}
```

That's the entire plugin block you'll find in each module's `build.gradle.kts` — no repeated
Kotlin/detekt/ktlint/toolchain boilerplate per module. Under the hood:

- **`library-conventions`** (`code/buildSrc/src/main/kotlin/library-conventions.gradle.kts`)
  applies `kotlin("jvm")`, `java-library`, detekt, ktlint, and Spring's
  `dependency-management` plugin (importing the Spring Boot BOM purely to keep transitive
  dependency versions consistent, even in non-Spring-Boot modules like `common-library`). It
  also configures:
  - Java toolchain 21, with generated `javadoc` and `sources` jars.
  - Kotlin compiler flag `-Xjsr305=strict` (treats `@Nullable`/`@Nonnull` annotations strictly)
    and JVM target 21.
  - Test tasks on JUnit Platform, skippable via `-PskipTests`, with
    `isFailOnNoMatchingTests = false`.
  - detekt with `buildUponDefaultConfig = true` and config from `code/config/detekt/detekt.yml`,
    plus a workaround that pins detekt's own tool classpath back to the project's Kotlin
    version — Spring's dependency-management BOM otherwise silently downgrades detekt's Kotlin
    stdlib and causes a version mismatch crash.
  - ktlint with `PLAIN` and `CHECKSTYLE` reporters.
- **`microservice-conventions`** (`code/buildSrc/src/main/kotlin/microservice-conventions.gradle.kts`)
  includes everything above, plus `kotlin("plugin.spring")`, `kotlin("plugin.jpa")`,
  `kotlin("plugin.allopen")`, `org.springframework.boot`, and `io.spring.dependency-management`
  for real Spring Boot app packaging. It also opens up
  `jakarta.persistence.{Entity,MappedSuperclass,Embeddable}` via `allOpen`, since
  `kotlin.plugin.allopen`'s built-in preset only covers Spring's own annotations, not JPA's —
  without this, Hibernate can't generate proxies for Kotlin's `final`-by-default classes.

Because these live in `buildSrc`, any change to a convention plugin applies to every module that
uses it the next time you build — there's no copy-pasting build logic between modules.

## 2. Everyday commands

Run these from `code/`:

```bash
./gradlew build                       # compile, test, and run all checks for every module
./gradlew test                        # run tests only
./gradlew test -PskipTests            # skip test execution (still compiles) - see note below
./gradlew :microservice:bootRun       # run the Spring Boot app locally
./gradlew ktlintCheck                 # verify formatting/import order, no changes made
./gradlew ktlintFormat --continue     # auto-fix formatting issues across all modules
./gradlew detekt                      # run static analysis
```

Notes:

- `-PskipTests` works because every module's `Test` tasks are configured with
  `onlyIf { !project.hasProperty("skipTests") }`. It's a project property, not a task flag, so it
  applies uniformly wherever you pass it (`./gradlew build -PskipTests` skips tests during a full
  build too).
- `--continue` on `ktlintFormat` is worth keeping as a habit: without it, Gradle stops at the
  first module that has issues instead of formatting all of them in one pass.
- `bootRun` only exists on `microservice` (the only module with the Spring Boot plugin applied),
  so it must be scoped with `:microservice:`.

### Before you push

A realistic pre-push checklist, in order (cheapest/fastest checks first so you fail fast):

```bash
cd code
./gradlew ktlintFormat --continue   # auto-fix formatting first, so detekt/tests see clean code
./gradlew detekt                   # static analysis - zero tolerance, see section 4
./gradlew build                    # full compile + test + ktlintCheck + detekt run
```

If `build` is slow during iteration, use `./gradlew test -PskipTests` or module-scoped tasks
(`./gradlew :common-library:test`) to shorten the loop, then run the full `./gradlew build`
before you actually push.

## 3. Code style: ktlint vs. detekt

Two tools police code quality here, and they have a deliberately clean division of labor:

- **`.editorconfig` (repo root) + ktlint** own **formatting and import order**. The
  `[{*.kt,*.kts}]` section approximates ktfmt/IntelliJ's official Kotlin style: 2-space indent,
  100-char max line length, trailing commas allowed, parameters wrapped one-per-line
  (`ij_kotlin_call_parameters_wrap = on_every_item`), and a fixed import layout:

  ```
  java.**, javax.**, kotlin.**, | org.**, com.**, | io.github.ankushtripathi.**, *
  ```

  (three blocks, blank-line separated: JDK/Kotlin stdlib, then `org.*`/`com.*` third-party, then
  this project's own packages, then everything else). `ktlintCheck` verifies this and
  `ktlintFormat` fixes it automatically — you should essentially never hand-format an import
  block or fight indentation manually.
- **`code/config/detekt/detekt.yml` + detekt** own **static analysis** — things a formatter
  can't fix, like missing docs, overly complex methods, magic numbers, or swallowed exceptions.
  Detekt's config file explicitly delegates formatting to ktlint: its own (deprecated,
  frozen-upstream) `formatting` rule set is not used.

**Rule of thumb when a check fails:** if it's about whitespace, blank lines, trailing commas, or
import order, run `ktlintFormat`. If it's about a rule name like `MagicNumber` or
`UndocumentedPublicClass`, that's detekt, and it needs an actual code change (see next section).

## 4. Static analysis policy

`code/config/detekt/detekt.yml` sets `build.maxIssues: 0` and `excludeCorrectable: false` — a
**zero-tolerance policy**. There is no threshold of "acceptable" findings; every detekt issue
must be fixed or explicitly and deliberately suppressed. The config also sets
`buildUponDefaultConfig: true`, so this file only lists deltas from detekt's defaults — any rule
not mentioned there is still active at its default setting.

Rules a new contributor will actually hit in practice:

- **`UndocumentedPublicClass`** — every public class needs a KDoc comment (test sources are
  excluded). *Why:* public types are the module's API surface; undocumented public classes are
  the most common source of "what does this even do" confusion for the next reader. Note
  function- and property-level KDoc rules (`UndocumentedPublicFunction`/`Property`) are
  intentionally left **off** — they get noisy fast on small private helpers.
- **`MagicNumber`** — active outside tests, ignoring `-1`, `0`, `1`, `2`. *Why:* an unexplained
  literal like `86400` buried in business logic is unreadable six months later; naming it
  (`val secondsPerDay = 86_400`) documents intent for free.
- **`MaxLineLength`** (120, excludes tests) — *why:* keeps diffs and side-by-side reviews
  readable. Note this is looser than `.editorconfig`'s 100-char target; ktlint/editor formatting
  will generally keep you under 120 anyway.
- **`LongMethod`** (threshold 40 lines) — *why:* a long method is usually doing more than one
  thing; splitting it improves testability and readability.
- **`TooGenericExceptionCaught`** (and its sibling `TooGenericExceptionThrown`,
  `SwallowedException`) — *why:* catching/throwing bare `Exception`/`RuntimeException` hides real
  failure modes from callers and makes error handling unpredictable; catch (or throw) the
  specific exception type you actually expect.
- **`WildcardImport`** — *why:* `import foo.bar.*` obscures exactly what's being pulled into
  scope and defeats the import-ordering convention ktlint enforces; always import explicit names.

Other active rules worth knowing about: `LongParameterList` (6 params for functions, 7 for
constructors), `CyclomaticComplexMethod` (15), `NestedBlockDepth` (4), `TooManyFunctions` (20),
`LargeClass` (300 lines), and `ReturnCount` (max 3 early returns per function). Copyright/license
header enforcement is explicitly **not** covered by either tool yet — it's flagged in the config
file's comments as a possible future addition (e.g. via Spotless's `licenseHeader` task).

### Fixing vs. suppressing

The intent is to fix the underlying issue — restructure the method, name the constant, narrow the
caught exception. Suppression is for genuine, justified exceptions, not a way to blanket-disable
a rule you find annoying:

```kotlin
@Suppress("MagicNumber") // HTTP status code table is inherently a list of numeric literals
private val retryableStatusCodes = setOf(429, 502, 503, 504)
```

Always include a comment explaining *why* the suppression is legitimate — a bare `@Suppress` with
no justification just defers the "why" question to the next reader (or reviewer). Never disable a
rule repo-wide in `detekt.yml` to work around one call site; suppress at the specific declaration
instead.

## 5. The version catalog (`libs.versions.toml`)

`code/gradle/libs.versions.toml` is Gradle's [version catalog](https://docs.gradle.org/current/userguide/platforms.html) —
the single source of truth for dependency and plugin versions across every module (and
`buildSrc`, whose own `build.gradle.kts` pulls plugin artifacts from `libs.*` too). Instead of
hardcoding a version string in a module's `build.gradle.kts`, you reference a catalog entry:

```kotlin
implementation(libs.resilience4j.circuitbreaker)
```

**To bump a dependency version:** edit the corresponding entry under `[versions]` — that's
usually the only line that needs to change, since every `[libraries]`/`[plugins]` entry that uses
`version.ref = "..."` picks it up automatically. For a dependency without a `version.ref` (some
`spring-boot-starter-*` artifacts are left unversioned deliberately, since their version is
pinned transitively by the Spring Boot BOM via `dependency-management`), there's nothing to bump
here at all — it follows the Spring Boot version instead.

Current notable versions (as of this writing):

| Dependency | Version |
| --- | --- |
| Kotlin | 2.0.21 |
| Spring Boot | 3.4.5 |
| Spring dependency-management plugin | 1.1.7 |
| ktlint (gradle plugin) | 12.2.0 |
| detekt | 1.23.8 |
| Flyway | 10.8.1 |
| JUnit | 5.11.4 |
| MockK | 1.13.10 |
| Resilience4j | 2.2.0 |
| springdoc-openapi | 2.7.0 |
| jjwt | 0.12.6 |

Also note `code/gradle.properties` pins `kotlin.code.style=official`, and the project uses
Gradle wrapper `8.14.3` — bumping the Gradle version itself is a separate step
(`./gradlew wrapper --gradle-version <version>`), not something the version catalog covers.

## 6. Extending the template with a new module

To add a new module that inherits all the shared conventions automatically:

1. Add it to `code/settings.gradle.kts`:

   ```kotlin
   include("my-new-module")
   ```

2. Create `code/my-new-module/build.gradle.kts` and apply the convention plugin that matches what
   the module is:

   - A plain library/shared code module (no Spring Boot packaging) — same shape as
     `common-library`/`common-test`:

     ```kotlin
     plugins {
         id("library-conventions")
     }

     dependencies {
         // module-specific dependencies, using libs.* from the version catalog where possible
     }
     ```

   - A runnable Spring Boot service — same shape as `microservice`:

     ```kotlin
     plugins {
         id("microservice-conventions")
     }

     springBoot {
         mainClass.set("io.github.ankushtripathi.setup.mynewmodule.ApplicationKt")
     }

     dependencies {
         // module-specific dependencies
     }
     ```

That's the minimum needed — the convention plugin brings the Kotlin/Java toolchain setup,
detekt, ktlint, test configuration, and (for `microservice-conventions`) Spring Boot/JPA wiring
along with it. You should not need to declare `kotlin("jvm")`, detekt, or ktlint plugin blocks
directly in a new module's `build.gradle.kts` — if you find yourself doing that, it usually means
the convention plugin is missing something that belongs in `buildSrc` instead.
