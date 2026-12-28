# Local media discovery runtime

## Change summary

Local folder discovery no longer performs a MediaStore lookup for every SAF
audio item. Candidates are collected from the granted document tree first.
When broad audio permission is available and the document belongs to Android's
external-storage DocumentsProvider, known physical paths are resolved against
MediaStore in batches of at most 300 paths. SAF-only scans stay inside the
persisted tree grant and do not query MediaStore at all. Unresolved files keep
their original provider URI and use the metadata fallback.

Metadata extracted from a file is cached in a bounded 10,000-entry persistent
LRU. Its identity is SHA-256 of `(URI, last-modified milliseconds, byte size)`;
replacement or modification invalidates the old entry. Metadata extraction is
limited to four concurrent retrievers, with at most 32 candidate jobs queued in
each chunk. Cache updates are persisted once at the end of a scan rather than
writing the preferences index for every file. A successful extraction with no
embedded tags is negative-cached; an extraction failure is not cached, so a
transient provider error does not poison future scans. Download-folder rows use
MediaStore's metadata directly when complete and only schedule container
extraction for incomplete rows.

The primary MediaStore library scan remains a single-cursor scan. Duplicate
identity rules, SAF read grants, unsupported-provider fallback, and the
`present()` offline-file check are retained.

## Reproducible validation

Set `ANDROID_HOME` to the installed SDK and run from the repository root:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
./gradlew :app:testProdDebugUnitTest --tests com.music.audify.LocalMediaFilterTest --tests com.music.audify.LocalAlbumTrackNumberTest --tests com.music.audify.data.LocalMediaDiscoveryRuntimeTest
./gradlew :app:connectedProdDebugAndroidTest --tests com.music.audify.data.LocalMediaDiscoveryInstrumentationTest
./gradlew :app:assembleProdDebug
./gradlew :app:assembleProdRelease
```

The runtime counters are available from
`LocalMediaDiscoveryMetrics.snapshot()` and report scan duration, provider
query count, metadata extraction count, cache hits/hit rate, maximum observed
extractor concurrency, and maximum observed Java heap usage at instrumentation
checkpoints. The heap field is a sampled high-water mark, not a continuous
allocation profiler.

## Before/after operation-count model

The following is a deterministic count derived from the original and updated
call paths, not a wall-clock benchmark. It assumes all paths are resolvable by
the MediaStore query and that each batch query succeeds.

| Candidate files | Original per-file lookups | Batched lookups | Reduction |
|---:|---:|---:|---:|
| 1 | 1 | 1 | 1x |
| 50 | 50 | 1 | 50x |
| 250 | 250 | 1 | 250x |
| 300 | 300 | 1 | 300x |
| 301 | 301 | 2 | 150.5x |
| 1,000 | 1,000 | 4 | 250x |
| 5,000 | 5,000 | 17 | 294.1x |

For SAF-only `scanChosenFolder()` and `scanDownloadFolder()` calls without
`READ_MEDIA_AUDIO`/legacy storage permission, the updated path performs zero
MediaStore resolution queries; it continues to issue the necessary SAF
directory-listing queries. The original implementation attempted a per-item
MediaStore canonicalization lookup. In a warm scan, unchanged cacheable files
also avoid metadata retriever creation entirely. First scans still need to
extract metadata for unresolved non-MediaStore files, now with concurrency
bounded at four.

## Measured status and 10x assessment

| Measurement | Baseline | Updated | Status |
|---|---:|---:|---|
| Targeted pre-change JVM test task | 3m 45s | — | Passed before edits |
| Focused post-change JVM test task | — | 8m 48s | 20 tests passed; 0 failures (includes Kotlin compilation) |
| Actual device scan duration | Not captured | Not captured | No ADB device/emulator connected |
| Actual peak process memory | Not captured | Not captured | Requires device profiling |
| Provider lookup count at 5,000 candidates | 5,000 | 17 (or 0 in SAF-only mode) | Deterministic call-path count; covered by unit test |
| Warm metadata extractions for unchanged cacheable files | Up to 5,000 | 0 | Cache behavior; device measurement pending |
| Maximum metadata extraction concurrency | 1 (sequential original path) | 4 | Enforced by semaphore; unit tested |

The query-count reduction exceeds 10x for libraries above 30 candidates when
the files resolve through the batch path. That does **not** establish a 10x
end-to-end scan-time improvement. End-to-end duration and real peak memory
remain unmeasured because this workspace has no connected Android device or
emulator. Do not use the operation-count ratios as scan-time claims.

## Remaining constraints

- Arbitrary third-party document providers do not expose a reliable filesystem
  path. Those files correctly bypass MediaStore batch matching and use their
  original SAF URI plus metadata cache.
- `DATA` is deprecated by Android but remains used only as a read-only matching
  key for shared-storage paths; query failure falls back to provider metadata.
- `songFromUri()` still performs one direct MediaStore lookup for a single
  user-opened file. This is not a library-wide per-track scan.
- Device profiling is still required to measure provider latency, retriever
  throughput, cache persistence behavior across process restarts, and true peak
  memory on small and 1k–5k track libraries.
