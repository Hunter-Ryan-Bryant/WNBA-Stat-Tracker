# 9. Ship the API as a GraalVM native image, built by CI

Status: accepted

## Context
The demo runs on Render's free tier: 0.1 CPU and 512 MB, sleeping after 15 minutes idle. On that
CPU the JVM image took about 3 minutes to start, even after tuning (Serial GC, C1-only JIT, and a
Java 25 AOT cache), and lazy initialisation didn't help. Visitors arriving after a quiet spell
waited minutes, and many would leave.

## Decision
Compile the API to a GraalVM 25 native executable with Spring Boot's `native` profile, and ship
that in a distroless image. Measured at 0.1 CPU / 512 MB: a normal cold start (data unchanged) went
from 178 s to 11.9 s, a fresh database from 194 s to 26.5 s, and memory from about 250 MB to 110 MB.

Making it work natively took:
- Spring's ahead-of-time processing with the **`prod` profile** at build time, because profiles and
  `@ConditionalOnProperty` are fixed when the image is built;
- **Hibernate build-time bytecode enhancement**, because a native image can't generate the proxy
  classes Hibernate otherwise creates at runtime for lazy associations;
- **reflection hints for springdoc's own Jackson mixins** (`SchemaTypeMixin` and its
  `TypeSetDeserializer`, plus the key-sorting mixins). Without them the native image's spec silently
  differed from `api/openapi.json` for array parameters. The JVM tests can't see this, so CI now
  compares the served spec with the committed one on every build;
- `-march=compatibility`, so the binary runs on whatever x86-64 CPU the host has.

The native compile needs about 7 GB of memory. On 2 CPUs and 6 GB it ran out of memory after 83
minutes, and Render's free builder has 2 CPUs and 8 GB with 500 build minutes a month. So **CI
builds the image** (4 CPUs, 16 GB, about 8 minutes), smoke-tests it, runs the end-to-end suite
against it, and publishes it to GitHub Container Registry tagged with the commit SHA. Render
builds a one-line Dockerfile that starts `FROM` that tag, using `RENDER_GIT_COMMIT`. An immutable tag
avoids Render's cache of mutable ones, and the service, its URL and the deploy-after-CI flow are
unchanged.

## Consequences
- A visit that wakes the sleeping service gets data in about 13 s (measured in production) instead
  of over 3 minutes.
- Backend builds in CI take longer, and native builds can't run on Windows directly (use Docker).
- Development and the test suite stay on the JVM, so a native-only problem is caught by the CI smoke
  and end-to-end tests, which run on the exact image that ships, not by `mvnw verify`.
- New reflection or resource needs (a library that loads classes by name, say) may need hints.
- Going back to the JVM is a revert of `backend/Dockerfile` and `render.yaml`.
