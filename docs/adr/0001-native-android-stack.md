# 0001: Native Android stack

Status: accepted

## Context

The app targets Android only, keeps its data on the device, and needs barcode scanning, reliable database migrations and room for later Android integrations. No server is to be hosted.

## Decision

Kotlin, Jetpack Compose and Room.

## Options considered

| Option | Strength | Limit |
|---|---|---|
| Kotlin, Compose, Room | Official tools, SQL checked at compile time, testable migrations, scanning and Android integrations without a bridge layer | Android only |
| Flutter, Drift | Good rendering, fast development | Its main strength, several platforms, is of no use here |
| React Native, Expo | TypeScript and React ecosystem | More dependencies and version upgrades |

## Consequences

- An iOS version would be a new project.
- Calculations live in a pure Kotlin module, testable on the JVM.
