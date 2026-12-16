# Workout Backend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Send saved run/walk records to Spring Boot and show actual server responses in a Vue page.

**Architecture:** Standalone in-memory Spring Boot API under backend/, with shared Vue fetch helpers and explicit record-sync state. Keep browser records as the local source for upload, and render server records separately.

**Tech Stack:** Java 22, Spring Boot 4.0.9, Maven 3.9.6, Vue 3, Vite, Node test runner.

**Spec:** docs/superpowers/specs/2026-11-18-workout-backend-design.md

## Global Constraints

- In-memory backend storage; no database or persistence.
- Reuse current visual design and page navigation, without adding Vue Router.
- Backend 8081; proxy /api for development and preview.
- Null distance/calories remain null; no fabricated exercise data.
- Failed uploads never discard locally saved records; repeated IDs do not duplicate records.
- This directory is not a Git repository: work in place, no worktree or commits.

## Review Focus

- Offline backend: local save succeeds and retry remains possible.
- Backend restart: upload all local records can restore cleared server state.
- Repeated upload and navigation: no duplicate records or stale error/success state.
- Invalid dates, negative metrics and wrong activity types must fail cleanly.
- Only server GET results appear in the server list, including loading and empty states.

### Task 1: Spring Boot API

**Files:** backend/pom.xml, Maven wrappers, src/main/java/com/heathbuddy/{HeathBuddyApplication,common/Result,workout/*,config/WebCorsConfig}.java, application.properties, src/test/java/com/heathbuddy/workout/WorkoutApiTests.java.

**Interfaces:** POST/GET /api/workouts with the DTO/envelope in the spec.

- [x] Write API tests for post/query/filter/deduplication/validation, run and observe failing compilation before implementation.
- [x] Implement validated records, synchronized in-memory store, controller/advice and local CORS.
- [x] Run backend tests; expect all cases pass.

### Task 2: Vue upload and server records page

**Files:** src/api/workouts.js, src/data/workoutSync.js, src/data/healthLog.js, src/components/health/RecordHistorySheet.vue, src/backendRecords.vue, src/record.vue, src/App.vue, vite.config.js, tests/workout-sync.test.js, package.json.

**Interfaces:** saveWorkout(summary) returns saved local entry; createWorkoutSync({ fetchImpl }) provides upload(record), uploadAll(records), refresh(type), records/loading/uploading/error/message reactive state; fetch helpers use AbortController timeout.

- [x] Write tests for payloads, real HTTP test fixture, invalid envelopes, backend failures, partial retry and stable IDs; observe failure.
- [x] Implement fetch/sync helpers and wire saved entries to automatic upload after local save.
- [x] Add server page accessible from records header with refresh/filter/reupload, preserving the current shell.
- [x] Frontend build passed. Further tests explicitly cancelled by the user; see progress ledger for the earlier partial result.

### Task 3: Documentation and integration

**Files:** README.md, backend/README.md, .gitignore.

- [x] Document IDEA opening backend/pom.xml, Java 22, startup commands, API examples, page entry, in-memory reset and offline retry.
- [x] Live HTTP/browser testing cancelled by the user; no verification services started.
- [x] Fresh static code review completed; corrected the filter-state issue. Further regression tests omitted per explicit user instruction.
- [x] Final results recorded; no verification services were started or left running.
