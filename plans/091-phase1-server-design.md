<!--
Copyright (c) 2026 Sachit. All rights reserved.
Project: AUDIFY
(Header copied from the other files in plans/; the maintainer is asked to confirm it for contributions.)
-->

# Plan 091 — Phase 1: Server Design (DRAFT)

**Status: draft for maintainer review. Docs only; nothing here is implemented.**
**Parent plan:** [091 — AUDIFY Identity and Lightweight Social Layer](091-audify-identity-and-social-layer.md)
**Builds on:** [Phase 0 audit and decisions](091-phase0-audit-and-backend-decision.md), sections 9, 12, 13 and 14.
**Related issue:** #23 — User Search & Following System

## 0. Scope

This document designs the server half of the social layer on the existing Cloudflare Worker: sign-in, profiles, username search, follows, blocks, and the privacy rules around them. It turns the decisions in Phase 0 section 13 into a database schema, an HTTP contract, and a delivery order. It also lists what is still undecided (section 12).

- **Database naming.** "Schema" here means the **server's** Cloudflare D1 database. The plans rule "never touch the database schema or Room migrations" concerns the Android app's local Room database. Nothing in this design touches Room.
- **Client contract.** The Kotlin side already exists as the vendor-neutral `SocialRepository` in `shared/` (open PR). Every endpoint below maps to one of its methods (section 5.1).
- **Verification.** The schema in Appendix A and every query in Appendix B were executed, not just written. Section 11 lists exactly what ran and what could not be checked.

## 1. What the person gets

| Feature | Phase | Server pieces |
|---|---|---|
| Sign in once, get a permanent Audify identity | 1a | Google sign-in, `accounts`, `identities`, `sessions` |
| Profile: username, display name, bio | 1b | `profiles`, username rules, cooldown, hold |
| Privacy: discoverable, and who may open the profile | 1b | `profiles.discoverable`, `profiles.profile_audience` |
| Profile picture | 1c | R2 bucket, `profiles.avatar_key` |
| Search other people by username | 2 | prefix query on `profiles.username_key` |
| Follow and unfollow; followers and following lists | 3 | `follows`, counters kept by triggers |
| Block people | 3 | `blocks`, enforced in every read |
| Public playlists on a profile | 5 (after Plan 075) | per-playlist audience, default private (section 4.3) |
| Listening statistics on a profile | later | explicit audience, default private |

Phases 1 to 3 are the MVP in Plan 091. Public playlists and statistics are the later "showcase" described in Phase 0 section 6; they are designed here only far enough that the MVP schema does not block them.

## 2. Architecture

- **One Worker.** The existing `audify-listen-together` Worker, as decided. Social code lives in its own modules under `core/backend/cloudflare/social/` and is dispatched first on the prefix `/api/social/`. It does not edit the party routes, limits, CORS or storage, and the Listen Together integration suite must pass unchanged (Phase 0 section 12, item 19).
- **D1 database `SOCIAL_DB`.** Chosen in Phase 0 section 11, item 1, because user search and follower lists are queries across all users, which fit an indexed relational database and would not fit one Durable Object per room. No social data goes through the global Durable Object `__audify_global__`.
- **R2 bucket `SOCIAL_AVATARS`** (phase 1c only): profile pictures. Whether R2 is available on the current plan, and its limits, must be checked before this phase.
- **Separate staging and production** D1 databases and Worker environments, so a social deploy is tested before it can reach the Worker that serves Listen Together (Phase 0 section 14, item 3).
- **Configuration.** Variables use the prefix `SOCIAL_`: `SOCIAL_GOOGLE_CLIENT_IDS` (public). The one secret is `SOCIAL_CURSOR_KEY`, set with `wrangler secret put` by the account owner. Nothing secret is committed.
- **Social routes are Worker-only.** The Go service has no database, so rolling back to it removes social features. The data stays in D1 (section 9).

## 3. Identity and sign-in

### 3.1 Model

An **account** is a random permanent id and nothing else. A **profile** is optional and comes later, when the person chooses a username. An **identity** links an account to a sign-in method: `(provider, subject)`. Follows, blocks and sessions all point at the account, never at a username or an email address. Adding email sign-in later means a new `identities` row and a new allowed `provider` value.

The existing cookie-based Google/YouTube login is **not** used: a cookie cannot be verified by a third party and must never be sent to an Audify server.

### 3.2 Google sign-in flow

1. The app asks `POST /api/social/auth/nonce`. The server stores the SHA-256 of a random nonce with a 5-minute expiry and returns the nonce.
2. The app uses the standard Google sign-in through Android Credential Manager, passing that nonce and the Web client id. This is a separate OAuth flow from the cookie login. Google returns an ID token.
3. The app sends `POST /api/social/auth/google` with `{ idToken, nonce }`.
4. The server verifies, in this order, and rejects on any failure:
   - the token's signature against Google's published public keys (cached according to their cache headers), with the algorithm fixed to RS256;
   - `iss` is Google's issuer;
   - `aud` is one of `SOCIAL_GOOGLE_CLIENT_IDS`;
   - `exp` is in the future, with a small clock skew allowance;
   - `nonce` equals a stored, unexpired, **unused** nonce, which is consumed atomically so the token cannot be replayed;
   - `sub` is present.
5. The server looks up `(google, sub)`. If it exists, it uses that account. If not, it creates an account and an identity in one batch. **Email and name claims are never used as identity and are not stored.**
6. The server creates a session: 32 random bytes, returned once as the token; only its SHA-256 is stored. The response carries `sessionToken`, `expiresAtMillis`, and the person's profile or `null` if they have not chosen a username yet.

Google's endpoint addresses and claim names above are from general knowledge and must be checked against Google's current documentation before implementation.

### 3.3 Sessions

Proposal: 30-day sliding expiry with a 90-day absolute limit; one session per device; `POST /api/social/auth/logout` revokes the current one; deleting the account revokes all of them. The token is sent as `Authorization: Bearer <token>`, and the app stores it with the same encrypted storage it already uses for other secrets. Because the token is random and high-entropy, a plain SHA-256 at rest is sufficient; no password hashing is involved anywhere.

## 4. Data model

### 4.1 Schema

Appendix A is the full migration, `migrations/0001_social_init.sql`. The points that matter:

- **`accounts`** holds only the permanent id.
- **`profiles.username_key` is `UNIQUE`**, so uniqueness is enforced by the database on the lowercase form, as the acceptance criteria require. `CHECK`s repeat the length and character rules, so even a bug in the Worker cannot store `"A B"` or a mixed-case key.
- **Counters are maintained by triggers** in the same statement as the follow, so `followers_count` and `following_count` cannot drift, and repeating a follow (`INSERT OR IGNORE`) cannot double count.
- **Blocks are enforced by the database as well:** inserting a follow across a block aborts, and inserting a block deletes any follow between the two, in both directions.
- **Username rules the database enforces itself:** a real rename must record its time and respect the 30-day cooldown (`username_cooldown`); a name held after a rename or after account deletion cannot be taken by anyone else (`username_held`). A capitalization-only change leaves the key alone, so it triggers neither. The 30 days appear as `2592000000` milliseconds, the same figure as `UsernameRules` and the shared vectors.
- **`username_holds` has no foreign key on purpose**, so a hold survives a deleted account. It stores the former account's opaque id for at most 30 days so that person can take the name back.

### 4.2 What is deliberately not stored

Email addresses, Google names or photos, IP addresses, listening history, and provider cookies. The only personal data is what the person types into their profile, plus the opaque Google `sub`.

### 4.3 Later: showcase playlists and statistics (not in migration 0001)

Sketch only, to show that the MVP does not block it:

- `profile_playlists(id, account_id, title, description, audience DEFAULT 'NOBODY', position, updated_at)` and `profile_playlist_tracks(playlist_id, position, source, source_id, title, artist, album, duration_ms)`. A "public playlist" is a **snapshot** the person chose to publish, not a live link to their library, and "public" means `audience = 'EVERYONE'`, set per playlist. Everything defaults to `NOBODY`. Unpublishing deletes the rows.
- Provider-independent track references are the open problem in Plan 075; this phase waits for it.
- A statistics showcase is an explicit aggregate snapshot the person publishes, with its own audience defaulting to `NOBODY`.

## 5. HTTP contract

All paths are under `/api/social/`. JSON bodies use the field names of the Kotlin models. Writes need `Authorization: Bearer`. Reads marked **anon** also work without it, as an anonymous viewer (`Relationship.NONE`).

| Method and path | Auth | Purpose | `SocialRepository` |
|---|---|---|---|
| `POST auth/nonce` | anon | issue a single-use nonce | — |
| `POST auth/google` | anon | exchange a Google ID token for a session | — |
| `POST auth/logout` | session | revoke this session | — |
| `GET me` | session | own profile; 404 if none yet | `ownProfile` |
| `PUT me/profile` | session | create the profile | `createProfile` |
| `PATCH me/profile` | session | rename, display name, bio, privacy | `updateProfile` |
| `PUT me/avatar` / `DELETE me/avatar` | session | profile picture (phase 1c) | — |
| `DELETE me` | session | delete the account | — |
| `GET profiles?q=&cursor=&limit=` | anon | search by username prefix | `searchProfiles` |
| `GET profiles/{username}` | anon | open a profile | `profile` |
| `GET accounts/{id}/followers`, `.../following` | anon | paged lists | `followers`, `following` |
| `PUT follows/{id}` / `DELETE follows/{id}` | session | follow and unfollow, idempotent | `follow`, `unfollow` |
| `PUT blocks/{id}` / `DELETE blocks/{id}` | session | block and unblock | `block`, `unblock` |
| `GET avatars/{key}` | anon | picture, cacheable | — |

`{id}` is the account id, which the Kotlin models call `userId`.

### 5.1 Errors

The body is `{ "error": "<SocialError name>" }`, with extra fields where useful:

| `SocialError` | Status | Notes |
|---|---|---|
| `NOT_SIGNED_IN`, `SESSION_EXPIRED` | 401 | |
| `NOT_FOUND` | 404 | also returned for blocked people, so a block is not revealed |
| `FORBIDDEN` | 403 | |
| `USERNAME_TAKEN` | 409 | includes names under hold |
| `USERNAME_COOLDOWN` | 409 | adds `nextChangeAllowedAtMillis` |
| `INVALID_INPUT` | 422 | bad username or text, bad or expired cursor, bad token |
| `RATE_LIMITED` | 429 | adds `Retry-After` |
| `SERVER` | 5xx | |

### 5.2 Who sees what

For every read the server computes the relationship from the database (`relationship` query in Appendix B) and applies the same rule as `Audience.allows` and `PrivacySettings`:

1. A block in either direction answers `NOT_FOUND` everywhere: profile, search, lists, counts.
2. The owner always sees their own profile.
3. Search returns only `discoverable = 1` profiles; the owner is always findable by themselves.
4. A profile is opened according to `profile_audience`; anonymous viewers are `Relationship.NONE`, so they see only `EVERYONE` profiles.
5. Follower and following **lists** apply the same block filter per row, and are shown only to viewers who may open the profile.

**Proposal for question 12.3:** when a viewer may not open a profile because of its audience (and is not blocked), return 200 with the summary (username, display name, picture) and `restricted: true`, and omit the bio and counts.

**Limit of blocking, to state in the interface:** a signed-out visitor is not anyone's blocked user, so a block cannot hide a **public** profile from them. Anything that must be hidden from specific people must not be public.

### 5.3 Cursors

Opaque, URL-safe, at most 256 characters: `base64url(payload) + "." + base64url(HMAC-SHA256(SOCIAL_CURSOR_KEY, payload))`. The payload is the last key of the page (`username_key` for search, `(created_at, account_id)` for lists) and the endpoint it belongs to. Anything malformed, forged or for another endpoint is `INVALID_INPUT`. Page limits are clamped to 1..50 by `SocialPaging.clamp`'s rule, on the server too. The shared vectors cover the syntax.

### 5.4 Search

Prefix of at least 2 characters after the shared normalization (`UsernameRules.searchPrefix`); results ordered by `username_key`; keyset paging. The query uses a range on the unique index (`>= prefix` and `< prefix || '{'`), not `LIKE`, because `LIKE` is case-insensitive in SQLite, treats `_` (a legal username character) as a wildcard, and cannot use the index.

## 6. Abuse, quota and caching

Free-plan facts from the repository README: 100,000 Worker requests per day, shared by Listen Together and everything here, and failing requests when it is exhausted. These are proposals, to be tuned from real usage:

- **The app** debounces typing (300 ms) and never searches below 2 characters.
- **Per-client rate limits**, keyed on a hash of the connecting address (no raw addresses stored): sign-in endpoints strict, search moderate, follow and block moderate, public reads generous. **Mechanism not decided:** it must not be the global Durable Object or Listen Together's limiter tables (Phase 0 section 14, item 2). Candidates are Cloudflare's Workers rate limiting binding, or counters spread over many keys. Availability and limits on the current plan must be checked first.
- **Caching:** anonymous profile and avatar responses can be cached for a short time (about 30 seconds, avatars longer, keyed by content). Responses that depend on the viewer are never cached.
- **Budget rule of thumb:** one profile open is one Worker request and about three D1 reads; one search page is one request and one indexed range read. The app should not call social endpoints on startup for people who never opened the feature.
- **No paid-plan decision** without reviewing real usage and cost (Phase 0 section 13, item 3). The Worker should log counts per endpoint, without tokens, queries or identifiers.
- **Housekeeping:** a scheduled Worker deletes expired sessions, nonces and holds (the `cleanup` statements in Appendix B).

## 7. Migrations, environments and rollback

- Migrations live in `core/backend/cloudflare/migrations/`, applied with `wrangler d1 migrations apply`. They are forward-only.
- Staging first, always. Contributors develop against local D1 (`--local`) and never need the production database id; whether the committed `database_id` can be a placeholder for local development has to be checked.
- **Rollback to the Go service** disables social features but must never discard data. Before any rollback: export the database (`wrangler d1 export`), note the Time Travel window (its length depends on the plan and must be checked), keep the Worker deployed with its data intact, and let clients show social as unavailable. Restoring is re-pointing, not migrating. The export and restore procedure must be tested on staging before launch.

## 8. Testing

- **Rules module** (JavaScript, in the Worker): passes every case in `shared/testvectors/social-v1.json`, in CI, alongside the Kotlin runner. A separate JavaScript implementation written from the documented rules already agrees with all 138 checks.
- **Database tests:** the schema checks used for this design (constraints, triggers, counters, holds, paging, query plans) become an automated test that runs against a real D1 engine or SQLite in CI.
- **Authorization matrix** against a local Worker: every endpoint as anonymous, signed in, owner, follower, mutual, and blocked.
- **Listen Together regression:** the existing suites run unchanged in the same CI job.

## 9. Delivery plan

Each item is its own small pull request. A later item does not start until the one before it has merged.

| # | PR | Needs |
|---|---|---|
| B1 | Worker CI and pinned Wrangler (open) | — |
| K1 | Shared social domain and test vectors (open) | — |
| B2 | Rules module and vector runner in the Worker, in CI | B1, K1 |
| B3 | Staging environment, D1 binding, migration 0001 | maintainer: D1 and account (12.1, 12.2) |
| B4 | Nonce, Google sign-in, sessions, logout | B3, Google Cloud OAuth clients (12.4) |
| B5 | Profile create and update, username rules, cooldown, hold, deletion | B4 |
| B6 | Search | B5 |
| B7 | Follows, followers and following, blocks | B6 |
| B8 | Profile pictures (R2) | B5, R2 check |
| A1 | Android: `SocialRepository` implementation, sign-in, profile, search and follow screens | B5 to B7 stable |
| S1 | Showcase playlists and statistics | Plan 075, A1 |

## 10. Acceptance

Everything in Phase 0 section 12 applies to every PR above, with these additions: each endpoint is covered by the authorization matrix before it merges; no social PR changes existing Listen Together code or tests; and the migration is applied to staging and exercised end to end before it is applied to production.

## 11. Verification log

**Run for this document** (Linux sandbox):

- Migration 0001 loaded and exercised on SQLite 3.45.1: **62 checks pass.** They cover duplicate usernames differing only by case, length and character rejection, follow counters and idempotence, deleting a follow twice, blocks removing follows and refusing new ones, search prefixes (including `_` not acting as a wildcard), keyset paging with equal timestamps, rename, capitalization-only change, cooldown and its boundary, hold and its boundary, reclaiming a held name, account deletion cascades, and cleanup.
- Every query in Appendix B uses an index; none scans a whole table or needs a temporary sort (checked with `EXPLAIN QUERY PLAN`).
- The same migration applied with the pinned Wrangler 4.161.0 in its **local D1 engine** (26 statements, 8 tables, 9 triggers), and double follow counters, duplicate username, follow across a block, and the rename cooldown all behaved correctly there.

**Not verified, and to be checked before the phase that depends on it:**

- Behaviour of **remote** D1 (foreign key enforcement, trigger support, batch atomicity), and D1's free-plan limits and Time Travel window.
- The Workers rate limiting binding and R2 on the current plan.
- Google's current endpoints, claim names, and the Credential Manager flow on a device.
- Real query cost at scale; the proposals in section 6 are not measured.
- Anything on the Android side: this document does not change the app.

## 12. Open questions for the maintainer

1. **D1:** is a D1 binding in the existing Worker and account acceptable, with staging and production databases? (Phase 0 section 13, item 1.)
2. **Account:** who creates the Cloudflare resources (staging and production D1, later R2), and how do two contributors get their own access without sharing a login?
3. **Restricted profiles:** is the proposal in section 5.2 (summary only, `restricted: true`) acceptable?
4. **Google Cloud:** who owns the OAuth project, and who registers the debug, release and CI signing certificates for the Android client?
5. **Sessions:** are 30 days sliding and 90 days absolute acceptable?
6. **Avatars:** upload only (square, at most 512 KB, re-encoded server side), or also allow importing the Google photo? (The proposal is upload only, so no third-party image address is ever shown to other people.)
7. **Account deletion:** is the 30-day hold of the username after deletion acceptable?
8. **Rate limiting:** is Cloudflare's rate limiting binding acceptable, if it is available on the current plan?

## Appendix A — migration 0001

```sql
-- AUDIFY social layer, migration 0001 (Cloudflare D1 / SQLite).
-- Identity, profiles, follows and blocks. Showcase playlists and statistics are a later migration.

-- The permanent identity. Server-generated, random, never reused, and never derived from a
-- username, an email address or any provider's id. Nothing else in this table on purpose.
CREATE TABLE accounts (
  id         TEXT PRIMARY KEY,
  created_at INTEGER NOT NULL
) WITHOUT ROWID;

-- How an account signs in. Adding email or another provider later is a new row plus a one-line
-- change to the CHECK, not a change to the account model.
CREATE TABLE identities (
  provider   TEXT NOT NULL CHECK (provider IN ('google')),
  subject    TEXT NOT NULL,                      -- the provider's stable id for the person ("sub")
  account_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  created_at INTEGER NOT NULL,
  PRIMARY KEY (provider, subject)
) WITHOUT ROWID;
CREATE INDEX idx_identities_account ON identities (account_id);

-- Only a SHA-256 hash of the session token is stored, never the token itself.
CREATE TABLE sessions (
  token_hash   TEXT PRIMARY KEY,
  account_id   TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  created_at   INTEGER NOT NULL,
  expires_at   INTEGER NOT NULL,
  last_used_at INTEGER NOT NULL
) WITHOUT ROWID;
CREATE INDEX idx_sessions_account ON sessions (account_id);
CREATE INDEX idx_sessions_expires ON sessions (expires_at);

-- Server-issued, single-use, short-lived nonces for Google sign-in. Stored hashed.
CREATE TABLE auth_nonces (
  nonce_hash TEXT PRIMARY KEY,
  expires_at INTEGER NOT NULL
) WITHOUT ROWID;
CREATE INDEX idx_auth_nonces_expires ON auth_nonces (expires_at);

-- The public face of an account. A row exists only once the person has chosen a username.
CREATE TABLE profiles (
  account_id       TEXT PRIMARY KEY REFERENCES accounts (id) ON DELETE CASCADE,
  username         TEXT NOT NULL,                -- as the person capitalized it
  username_key     TEXT NOT NULL UNIQUE,         -- lowercase; uniqueness is enforced HERE, by the database
  display_name     TEXT NOT NULL,
  bio              TEXT NOT NULL DEFAULT '',
  avatar_key       TEXT,                         -- object key in R2; NULL means the default avatar
  discoverable     INTEGER NOT NULL DEFAULT 1 CHECK (discoverable IN (0, 1)),
  profile_audience TEXT NOT NULL DEFAULT 'EVERYONE'
                   CHECK (profile_audience IN ('EVERYONE', 'MUTUAL_FOLLOWERS', 'NOBODY')),
  followers_count  INTEGER NOT NULL DEFAULT 0 CHECK (followers_count >= 0),
  following_count  INTEGER NOT NULL DEFAULT 0 CHECK (following_count >= 0),
  renamed_at       INTEGER,                      -- last REAL rename (epoch ms); NULL until the first one
  created_at       INTEGER NOT NULL,
  updated_at       INTEGER NOT NULL,
  CHECK (username_key = lower(username)),
  CHECK (length(username_key) BETWEEN 3 AND 20),
  CHECK (username_key NOT GLOB '*[^a-z0-9_]*')
);

-- A username that was given up stays unavailable to everyone else until hold_until.
-- former_account may reclaim it. No foreign key: the hold must outlive a deleted account.
CREATE TABLE username_holds (
  username_key   TEXT PRIMARY KEY,
  former_account TEXT,
  hold_until     INTEGER NOT NULL
) WITHOUT ROWID;
CREATE INDEX idx_username_holds_until ON username_holds (hold_until);

CREATE TABLE follows (
  follower_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  followee_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  created_at  INTEGER NOT NULL,
  PRIMARY KEY (follower_id, followee_id),
  CHECK (follower_id <> followee_id)
) WITHOUT ROWID;
-- Both directions, newest first, with the id as the tie-breaker so paging by (created_at, id) is exact.
CREATE INDEX idx_follows_followers ON follows (followee_id, created_at DESC, follower_id DESC);
CREATE INDEX idx_follows_following ON follows (follower_id, created_at DESC, followee_id DESC);

CREATE TABLE blocks (
  blocker_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  blocked_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
  created_at INTEGER NOT NULL,
  PRIMARY KEY (blocker_id, blocked_id),
  CHECK (blocker_id <> blocked_id)
) WITHOUT ROWID;
CREATE INDEX idx_blocks_blocked ON blocks (blocked_id, blocker_id);

-- Counters are kept by the database, in the same transaction as the change, so they cannot drift.
-- INSERT OR IGNORE of an existing follow fires nothing, so repeating a follow never double counts.
CREATE TRIGGER trg_follows_insert AFTER INSERT ON follows
BEGIN
  UPDATE profiles SET followers_count = followers_count + 1 WHERE account_id = NEW.followee_id;
  UPDATE profiles SET following_count = following_count + 1 WHERE account_id = NEW.follower_id;
END;

CREATE TRIGGER trg_follows_delete AFTER DELETE ON follows
BEGIN
  UPDATE profiles SET followers_count = max(followers_count - 1, 0) WHERE account_id = OLD.followee_id;
  UPDATE profiles SET following_count = max(following_count - 1, 0) WHERE account_id = OLD.follower_id;
END;

-- Defense in depth: nobody can follow across a block, whatever the application code does.
CREATE TRIGGER trg_follows_not_blocked BEFORE INSERT ON follows
WHEN EXISTS (
  SELECT 1 FROM blocks
  WHERE (blocker_id = NEW.follower_id AND blocked_id = NEW.followee_id)
     OR (blocker_id = NEW.followee_id AND blocked_id = NEW.follower_id)
)
BEGIN
  SELECT RAISE(ABORT, 'blocked');
END;

-- Blocking someone removes any follow between the two, in both directions.
CREATE TRIGGER trg_blocks_insert AFTER INSERT ON blocks
BEGIN
  DELETE FROM follows
  WHERE (follower_id = NEW.blocker_id AND followee_id = NEW.blocked_id)
     OR (follower_id = NEW.blocked_id AND followee_id = NEW.blocker_id);
END;

-- Username rules that must hold even if the application code is wrong. 2592000000 ms = 30 days,
-- the same figure as UsernameRules.CHANGE_COOLDOWN_MILLIS and RELEASED_NAME_HOLD_MILLIS.
-- A held name is unavailable to everyone except the account that released it.
CREATE TRIGGER trg_profiles_name_held_insert BEFORE INSERT ON profiles
WHEN EXISTS (
  SELECT 1 FROM username_holds
  WHERE username_key = NEW.username_key AND hold_until > NEW.updated_at
    AND coalesce(former_account, '') <> NEW.account_id
)
BEGIN
  SELECT RAISE(ABORT, 'username_held');
END;

CREATE TRIGGER trg_profiles_name_held_update BEFORE UPDATE OF username_key ON profiles
WHEN NEW.username_key <> OLD.username_key AND EXISTS (
  SELECT 1 FROM username_holds
  WHERE username_key = NEW.username_key AND hold_until > NEW.updated_at
    AND coalesce(former_account, '') <> NEW.account_id
)
BEGIN
  SELECT RAISE(ABORT, 'username_held');
END;

-- A real rename (the lowercase key changes) must record its time and respect the cooldown.
-- A capitalization-only change leaves the key alone, so none of these triggers fire for it.
CREATE TRIGGER trg_profiles_cooldown BEFORE UPDATE OF username_key ON profiles
WHEN NEW.username_key <> OLD.username_key
 AND (NEW.renamed_at IS NULL
      OR (OLD.renamed_at IS NOT NULL AND NEW.renamed_at < OLD.renamed_at + 2592000000))
BEGIN
  SELECT RAISE(ABORT, 'username_cooldown');
END;

-- After a real rename the old name is held for 30 days, and a name the person is taking back
-- from their own hold stops being held.
CREATE TRIGGER trg_profiles_rename AFTER UPDATE OF username_key ON profiles
WHEN NEW.username_key <> OLD.username_key
BEGIN
  INSERT OR REPLACE INTO username_holds (username_key, former_account, hold_until)
  VALUES (OLD.username_key, OLD.account_id, NEW.renamed_at + 2592000000);
  DELETE FROM username_holds WHERE username_key = NEW.username_key AND former_account = NEW.account_id;
END;

-- Deleting an account releases its username into the same 30-day hold.
CREATE TRIGGER trg_profiles_delete AFTER DELETE ON profiles
BEGIN
  INSERT OR REPLACE INTO username_holds (username_key, former_account, hold_until)
  VALUES (OLD.username_key, OLD.account_id, CAST(strftime('%s', 'now') AS INTEGER) * 1000 + 2592000000);
END;
```

## Appendix B — canonical queries

Named parameters are written `:like_this`. The viewer is `NULL` for an anonymous caller.

**search** — Search by username prefix, one page.

```sql
SELECT p.account_id, p.username, p.display_name, p.avatar_key
FROM profiles AS p
WHERE p.username_key >= :lo AND p.username_key < :hi   -- :lo = prefix, :hi = prefix || '{' ('{' sorts just after 'z')
  AND p.username_key > :after                          -- keyset cursor; '' for the first page
  AND p.discoverable = 1
  AND NOT EXISTS (SELECT 1 FROM blocks AS b
        WHERE (b.blocker_id = :viewer AND b.blocked_id = p.account_id)
           OR (b.blocker_id = p.account_id AND b.blocked_id = :viewer))
ORDER BY p.username_key
LIMIT :limit;
```

**followers** — People who follow `:target`, newest first, one page.

```sql
SELECT f.follower_id AS account_id, f.created_at, p.username, p.display_name, p.avatar_key
FROM follows AS f
JOIN profiles AS p ON p.account_id = f.follower_id
WHERE f.followee_id = :target
  AND (f.created_at, f.follower_id) < (:after_ts, :after_id)   -- first page: 9223372036854775807, ''
  AND NOT EXISTS (SELECT 1 FROM blocks AS b
        WHERE (b.blocker_id = :viewer AND b.blocked_id = f.follower_id)
           OR (b.blocker_id = f.follower_id AND b.blocked_id = :viewer))
ORDER BY f.created_at DESC, f.follower_id DESC
LIMIT :limit;
```

**following** — People `:target` follows, newest first, one page.

```sql
SELECT f.followee_id AS account_id, f.created_at, p.username, p.display_name, p.avatar_key
FROM follows AS f
JOIN profiles AS p ON p.account_id = f.followee_id
WHERE f.follower_id = :target
  AND (f.created_at, f.followee_id) < (:after_ts, :after_id)
  AND NOT EXISTS (SELECT 1 FROM blocks AS b
        WHERE (b.blocker_id = :viewer AND b.blocked_id = f.followee_id)
           OR (b.blocker_id = f.followee_id AND b.blocked_id = :viewer))
ORDER BY f.created_at DESC, f.followee_id DESC
LIMIT :limit;
```

**relationship** — The three facts that become `Relationship.of`.

```sql
SELECT
  EXISTS (SELECT 1 FROM follows WHERE follower_id = :viewer AND followee_id = :owner) AS viewer_follows_owner,
  EXISTS (SELECT 1 FROM follows WHERE follower_id = :owner AND followee_id = :viewer) AS owner_follows_viewer,
  EXISTS (SELECT 1 FROM blocks WHERE (blocker_id = :viewer AND blocked_id = :owner)
                                  OR (blocker_id = :owner AND blocked_id = :viewer)) AS blocked;
```

**name_available** — Whether a key may be taken by `:me` now (the database re-checks this itself).

```sql
SELECT NOT EXISTS (SELECT 1 FROM profiles WHERE username_key = :key)
   AND NOT EXISTS (SELECT 1 FROM username_holds
                   WHERE username_key = :key AND hold_until > :now AND coalesce(former_account, '') <> :me) AS available;
```

**profile_by_username** — Open a profile by the lowercase key.

```sql
SELECT account_id, username, display_name, bio, avatar_key, discoverable, profile_audience,
       followers_count, following_count, renamed_at
FROM profiles WHERE username_key = :key;
```

**follow** — Idempotent follow.

```sql
INSERT OR IGNORE INTO follows (follower_id, followee_id, created_at) VALUES (:me, :target, :now);
```

**unfollow** — Idempotent unfollow.

```sql
DELETE FROM follows WHERE follower_id = :me AND followee_id = :target;
```

**block** — Block, which also removes any follow between the two.

```sql
INSERT OR IGNORE INTO blocks (blocker_id, blocked_id, created_at) VALUES (:me, :target, :now);
```

**rename** — A real rename. The database refuses it inside the cooldown or onto a held name and records the hold.

```sql
UPDATE profiles
SET username = :new_display, username_key = :new_key, renamed_at = :now, updated_at = :now
WHERE account_id = :me;
```

**capitalization** — A capitalization-only change; the key is untouched, so no cooldown and no hold.

```sql
UPDATE profiles SET username = :new_display, updated_at = :now WHERE account_id = :me;
```

**cleanup** — Scheduled housekeeping.

```sql
DELETE FROM sessions WHERE expires_at <= :now;
DELETE FROM auth_nonces WHERE expires_at <= :now;
DELETE FROM username_holds WHERE hold_until <= :now;
```
