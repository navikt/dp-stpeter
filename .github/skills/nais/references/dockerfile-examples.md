# Dockerfile examples for Nav

Examples for `instructions/docker.instructions.md`. The rules live in that file; this page only shows them applied.

## Base image choices

```dockerfile
# ✅ Chainguard from Nav's registry
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:bd15136c298e0239d935f9f478865576fa4b10e0b2ef44fcf320885eebb21079
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/node:22-slim@sha256:451ccf8356cc6d8a414f2b03c25f384a02c93daff511ec511cf63abebacc27b2

# ✅ Free Chainguard for Go and nginx
FROM cgr.dev/chainguard/go:latest@sha256:2ba57c427ac6635ac4f47ac546fd8d9277432bec159a93adce288a594b16269b
FROM cgr.dev/chainguard/static:latest@sha256:9616212efb30553fb3426d2ce6dc82ff0c0199b209052683a76401331b654b80
FROM cgr.dev/chainguard/nginx:latest@sha256:97b5c79c72a8c954fae7fd2b02579cd6717d6a0e26550a7fa623cc0127c87d39

# ⚠️ Google distroless works, but Chainguard is preferred at Nav
FROM gcr.io/distroless/java21-debian12:nonroot@sha256:7e37784d94dccbf5ccb195c73b295f5ad00cd266512dfbac12eb9c3c28f8077d
FROM gcr.io/distroless/static-debian12:nonroot@sha256:afa5c872c891853ca7fcf1f12c3edb23f7eeef36189728842dd51042ff57f7ab

# ❌ Avoid full OS images
FROM ubuntu:22.04@sha256:f8094bc50f643efc04935a4bc01e4050c7e117cfaefc6653c8215aa876f7762f
FROM openjdk:21
```

## Multi-stage builds per stack


### JVM applications (build outside Dockerfile)

```dockerfile
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:bd15136c298e0239d935f9f478865576fa4b10e0b2ef44fcf320885eebb21079
ENV TZ="Europe/Oslo"
COPY target/app.jar app.jar
CMD ["-jar","app.jar"]
```

### JVM with build in Dockerfile (Kotlin/Java)

```dockerfile
FROM gradle:8-jdk21@sha256:443da3d1fae2b4da2f4ca1e2de1d232bed1efa8180a4d6788a32ce966d38f4b9 AS build
WORKDIR /app
COPY build.gradle.kts settings.gradle.kts ./
COPY gradle ./gradle
RUN gradle dependencies --no-daemon
COPY src ./src
RUN gradle shadowJar --no-daemon

FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:bd15136c298e0239d935f9f478865576fa4b10e0b2ef44fcf320885eebb21079
WORKDIR /app
COPY --from=build /app/build/libs/*-all.jar app.jar
CMD ["-jar", "app.jar"]
```

### Spring Boot

```dockerfile
FROM gradle:8-jdk21@sha256:443da3d1fae2b4da2f4ca1e2de1d232bed1efa8180a4d6788a32ce966d38f4b9 AS build
WORKDIR /app
COPY . .
RUN gradle bootJar --no-daemon

FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:bd15136c298e0239d935f9f478865576fa4b10e0b2ef44fcf320885eebb21079
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Go

```dockerfile
FROM cgr.dev/chainguard/go:latest@sha256:2ba57c427ac6635ac4f47ac546fd8d9277432bec159a93adce288a594b16269b AS builder
ENV GOOS=linux
ENV CGO_ENABLED=0
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN go build -a -installsuffix cgo -o /bin/app .

FROM cgr.dev/chainguard/static:latest@sha256:9616212efb30553fb3426d2ce6dc82ff0c0199b209052683a76401331b654b80
WORKDIR /app
COPY --from=builder /bin/app /app/app
ENTRYPOINT ["/app/app"]
```

### Node.js

```dockerfile
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/node:22-slim@sha256:451ccf8356cc6d8a414f2b03c25f384a02c93daff511ec511cf63abebacc27b2
ENV NODE_ENV=production
ENV NPM_CONFIG_CACHE=/tmp
WORKDIR /app
COPY dist dist/
COPY server server/
EXPOSE 8080
CMD ["server/dist/index.js"]
```

### Node.js with build in Dockerfile

```dockerfile
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/node:22-dev@sha256:932e9bb9fb07012c488cd3263ee15fcbba76de2222a66fa8c4b4e50318cc5c48 AS builder
WORKDIR /app
COPY . /app
RUN npm ci
RUN npm run build

FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/node:22-slim@sha256:451ccf8356cc6d8a414f2b03c25f384a02c93daff511ec511cf63abebacc27b2
WORKDIR /app
COPY --from=builder /app /app
CMD ["build/server.js"]
```

### Python with build in Dockerfile

```dockerfile
FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/python:3.15-dev@sha256:2930d13701ad8aae177e93b57ddc6448a8ccdcfbfbc80e3c9b3b5904ce25379e AS builder
WORKDIR /app
RUN python3 -m venv venv
ENV PATH=/app/venv/bin:$PATH
COPY requirements.txt requirements.txt
RUN pip install -r requirements.txt

FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/python:3.15@sha256:f4797879d74cac7a92a3c5737c264a30384c38c5c74a6849035be33a45eb514e AS runner
WORKDIR /app
COPY src/ .
COPY --from=builder /app/venv /app/venv
ENV PATH="/app/venv/bin:$PATH"
ENTRYPOINT ["python", "main.py"]
```

### Nginx

```dockerfile
FROM cgr.dev/chainguard/node:latest-dev@sha256:4a86eebb79a071cb547e36428e392f48e0e71b20c0f75ec9aefb6649d87ae271 AS build
USER root
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM cgr.dev/chainguard/nginx@sha256:97b5c79c72a8c954fae7fd2b02579cd6717d6a0e26550a7fa623cc0127c87d39 AS production
COPY --from=build /app/build /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 8080
```

## Non-root and minimal COPY

```dockerfile
# ✅ Chainguard images run as non-root by default; no USER instruction needed

# ✅ For other base images, run as non-root. Pick one of these alternatives:

# Alternative 1, distroless
USER nonroot

# Alternative 2, numeric UID
USER 1001

# Alternative 3, Alpine: create the account as root, then switch
RUN adduser --system --uid 1001 app
USER app

# ✅ Minimal COPY: only the artifact into the final stage
COPY --from=build /app/build/libs/app.jar .

# ❌ Wrong: copies secrets, test files, .git
COPY . .
```

## Layer caching

```dockerfile
# ✅ Copy dependency files first
COPY go.mod go.sum ./
RUN go mod download
COPY . .

# ❌ Wrong: invalidates the cache on any file change
COPY . .
RUN go mod download && go build
```

## CI with `nais/docker-build-push`

```yaml
jobs:
  build:
    runs-on: ubuntu-latest
    permissions:
      contents: read
      id-token: write
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - uses: nais/docker-build-push@588f76a6f45aeb1e75d5e8417ec6ef6d79b2b39f # v0
        id: docker-push
        with:
          team: <myteam>
```
