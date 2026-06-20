<div align="center">

# 🗄️ Distributed Key-Value Store

**A Redis-inspired distributed key-value store, built from scratch in Java.**

Multi-threaded TCP server · Thread-safe storage · Crash recovery · Primary-replica replication

[![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)](https://openjdk.org/)
[![Build](https://img.shields.io/badge/build-passing-brightgreen)]()
[![License](https://img.shields.io/badge/license-MIT-blue)]()
[![Status](https://img.shields.io/badge/status-active-success)]()

[Features](#-features) • [Architecture](#-architecture) • [Quick Start](#-quick-start) • [Commands](#-commands) • [Performance](#-performance) • [Design Decisions](#-design-decisions)

</div>

---

## 📖 Overview

Most key-value stores are something you *use* — Redis, Memcached, DynamoDB. This one is something I *built*, to understand exactly what's happening underneath those tools.

Every core piece of a real distributed datastore is implemented here from first principles: a thread-safe storage engine, a custom wire protocol, a multi-threaded TCP server, crash-safe persistence, and primary-replica replication. No frameworks, no shortcuts — just `java.net`, `java.util.concurrent`, and a lot of careful reasoning about what can go wrong when multiple machines and threads touch the same data.

> 📍 **Why this project exists:** built as a systems-programming portfolio piece to demonstrate concurrency, networking, and distributed-systems fundamentals — the exact skills behind real infrastructure at scale.

---

## ✨ Features

| | |
|---|---|
| 🔒 **Thread-safe storage** | `ReentrantReadWriteLock` lets reads run concurrently while writes are serialized |
| 🌐 **Custom TCP protocol** | Lightweight text protocol inspired by Redis's RESP |
| 🧵 **Multi-threaded server** | Fixed thread pool handles concurrent clients without unbounded resource growth |
| 💾 **Write-Ahead Log** | Every write hits disk *before* memory — data survives a crash or restart |
| 🔁 **Primary-replica replication** | Writes on the primary are forwarded to replicas; replicas reject direct writes |
| ⌨️ **Interactive CLI** | A `redis-cli`-style client, plus a built-in throughput benchmark |

---

## 🏗️ Architecture

```
                         ┌─────────────────────────────┐
        writes/reads     │          PRIMARY            │
      ───────────────▶   │   KVServer (thread pool)    │
                         │   KVStore  (RWLock + Map)    │
                         │   WAL      (crash recovery)  │
                         └──────────────┬───────────────┘
                                        │
                              forwards every write
                                        │
                                        ▼
                         ┌─────────────────────────────┐
         reads only      │          REPLICA            │
      ◀───────────────   │   KVServer (thread pool)    │
       (writes rejected) │   KVStore  (RWLock + Map)    │
                         │   WAL      (crash recovery)  │
                         └─────────────────────────────┘
```

Each `KVServer` runs a fixed-size `ExecutorService` thread pool — every connected client gets its own thread, and all threads share one thread-safe `KVStore`.

### Request lifecycle

```
Client → "SET name Kislay" → ClientHandler → Command.parse()
                                                    │
                                                    ▼
                                          KVStore.set(key, value)
                                                    │
                                    1. WAL.logSet()  (disk, first)
                                    2. map.put()      (memory, second)
                                                    │
                                                    ▼
                              [PRIMARY only] forward to all replicas
                                                    │
                                                    ▼
                                         Response.OK → Client
```

---

## ⚙️ How It Works

**Write path (primary)**
1. Client sends `SET key value` over TCP
2. `ClientHandler` parses it via `Command.parse()`
3. `KVStore.set()` logs to the WAL **first**, then updates the in-memory map
4. If this node is PRIMARY, the write is forwarded to every registered replica

**Crash recovery**
On startup, each node replays its WAL file line-by-line, rebuilding in-memory state exactly as it was before shutdown — no data loss, even after a hard crash.

**Replication**
A replica registers with `REPLICATE <host> <port>`. The primary opens a *separate* connection back to that replica and streams every write to it. Replicas reject direct writes from regular clients (`READONLY` error), keeping the primary as the single source of truth.

---

## 🚀 Quick Start

### Requirements
- Java 17+

### Compile

```bash
javac -d out src/main/java/com/kvstore/core/KVStore.java src/main/java/com/kvstore/core/WALManager.java src/main/java/com/kvstore/protocol/Command.java src/main/java/com/kvstore/protocol/Response.java src/main/java/com/kvstore/replication/Role.java src/main/java/com/kvstore/replication/ReplicationManager.java src/main/java/com/kvstore/server/ClientHandler.java src/main/java/com/kvstore/server/KVServer.java src/main/java/com/kvstore/client/KVClient.java src/main/java/com/kvstore/Main.java
```

### Run as Primary

```bash
java -cp out com.kvstore.Main --port 6379 --role primary --wal data/wal-primary.log
```

### Run as Replica (separate terminal)

```bash
java -cp out com.kvstore.Main --port 6380 --role replica --wal data/wal-replica.log
```

### Connect with the CLI client

```bash
java -cp out com.kvstore.client.KVClient
```

### Example session

```
kvstore> SET name Kislay
+OK
kvstore> GET name
Kislay
kvstore> REPLICATE localhost 6380
+OK
kvstore> BENCHMARK 1000
Running 1000 SET operations...
Completed 1000 ops in 312 ms  ->  3205 ops/sec
```

---

## 💬 Commands

| Command | Description |
|---|---|
| `SET key value` | Store a key-value pair |
| `GET key` | Retrieve a value (or nil) |
| `DELETE key` | Remove a key |
| `EXISTS key` | Check if a key exists |
| `REPLICATE host port` | Register a replica (primary only) |
| `BENCHMARK n` | Client-side: run *n* sequential SET ops and report throughput |

---

## ⚡ Performance

Measured with the built-in benchmark — single client, sequential requests, localhost:

| Operations | Time | Throughput |
|---|---|---|
| 1,000 | ~XXX ms | ~X,XXX ops/sec |
| 10,000 | ~XXX ms | ~X,XXX ops/sec |

> Replace the placeholders above with your real numbers from `BENCHMARK 1000` / `BENCHMARK 10000`. These reflect single-client sequential throughput including full round-trip latency — concurrent multi-client aggregate throughput is typically higher, since the thread pool processes clients in parallel.

---

## 🎯 Design Decisions

| Decision | Why |
|---|---|
| `ReentrantReadWriteLock` over a single lock | Reads vastly outnumber writes in typical KV workloads — concurrent reads avoid unnecessary serialization |
| WAL write *before* memory update | Guarantees any acknowledged write survives a crash, since the log entry exists on disk first |
| Asynchronous replication | Primary doesn't wait for replica ack before replying — prioritizes write latency over strict consistency, same default as Redis |
| Fixed-size thread pool | Bounds resource usage under heavy connection load instead of spawning unbounded threads |

---

## 📁 Project Structure

```
distributed-kv/
├── src/main/java/com/kvstore/
│   ├── core/
│   │   ├── KVStore.java          # Thread-safe storage engine
│   │   └── WALManager.java       # Write-Ahead Log
│   ├── server/
│   │   ├── KVServer.java         # TCP server + thread pool
│   │   └── ClientHandler.java    # Per-client request handler
│   ├── replication/
│   │   ├── ReplicationManager.java  # Primary → replica forwarding
│   │   └── Role.java             # PRIMARY / REPLICA enum
│   ├── protocol/
│   │   ├── Command.java          # Command parser
│   │   └── Response.java         # Response formatter
│   ├── client/
│   │   └── KVClient.java         # Interactive CLI client + benchmark
│   └── Main.java                 # Entry point + CLI arg parsing
└── README.md
```

---

## 🔭 What I'd Add Next

- [ ] Replica disconnect handling (currently assumes replicas stay connected)
- [ ] Snapshotting / WAL compaction for large datasets
- [ ] Configurable consistency levels (e.g., wait for replica ack before responding)
- [ ] Multi-replica load-balanced reads

---

<div align="center">

**Built by [Kislay](https://github.com/KislayTinker)**

If this project was interesting or useful, a ⭐ on the repo is always appreciated.

</div>
