import type { LyricsCandidate } from "@/shared/contracts/lyrics";
import { isSavedTrack, readSavedLyrics } from "@/shared/media/saved";
import { audifyDb } from "@/shared/storage/audifyDb";
import {
  isLyricsCandidate,
  isProvisionalLyricsCandidate,
  lyricsCache,
  lyricsTtlMs,
  shouldCacheLyricsCandidate,
} from "./lyricsCache";
import type { LyricsProviderOption } from "./lyricsStore";

export type HeldOrigin = "cache" | "device";

export interface HeldLyrics {
  trackId: string;
  candidate: LyricsCandidate;
  availableProviders: LyricsProviderOption[];
  etag?: string;
  lastCheckedAt: number;
  userLocked: boolean;
  stale: boolean;
  origin: HeldOrigin;
}

function optionOf(candidate: LyricsCandidate): LyricsProviderOption {
  return {
    provider: candidate.provider,
    syncLevel: candidate.syncLevel,
    quality: candidate.quality.total,
    candidate,
  };
}

export function needsServerCheck(held: HeldLyrics, now: number): boolean {
  if (held.userLocked) return false;
  if (held.stale || held.origin === "device") return true;
  if (isProvisionalLyricsCandidate(held.candidate)) return true;
  return now - held.lastCheckedAt >= lyricsTtlMs(held.candidate.syncLevel);
}

export function conditionalEtag(held: HeldLyrics): string | undefined {
  return held.origin === "cache" && !held.stale ? held.etag : undefined;
}

export async function readHeldLyrics(
  trackId: string,
): Promise<HeldLyrics | null> {
  const record = await audifyDb.getLyrics(trackId).catch(() => null);
  if (record?.candidate) {
    return {
      trackId,
      candidate: record.candidate,
      availableProviders: record.availableProviders?.length
        ? record.availableProviders
        : [optionOf(record.candidate)],
      ...(record.etag ? { etag: record.etag } : {}),
      lastCheckedAt: record.lastCheckedAt || 0,
      userLocked: Boolean(record.userLocked),
      stale: Boolean(record.stale),
      origin: "cache",
    };
  }
  const saved = await readSavedLyrics(trackId, isLyricsCandidate);
  if (!saved) return null;
  return {
    trackId,
    candidate: saved,
    availableProviders: [optionOf(saved)],
    lastCheckedAt: 0,
    userLocked: false,
    stale: false,
    origin: "device",
  };
}

export async function storeLyrics(
  trackId: string,
  candidate: LyricsCandidate,
  providers: LyricsProviderOption[],
  etag?: string,
): Promise<void> {
  if (!shouldCacheLyricsCandidate(candidate)) return;
  const now = Date.now();
  lyricsCache.delete(trackId);
  lyricsCache.set(trackId, candidate, providers);
  await audifyDb
    .putLyrics({
      trackId,
      syncLevel: candidate.syncLevel,
      quality: candidate.quality.total,
      activeProvider: candidate.provider,
      availableProviders: providers,
      rawLyrics: candidate.lyrics.content,
      rawFormat: candidate.lyrics.format,
      candidate,
      ...(etag ? { etag } : {}),
      lastCheckedAt: now,
      updatedAt: now,
    })
    .catch(() => undefined);
  const bridge =
    typeof window === "undefined" ? undefined : window.audifyElectron;
  if (bridge && isSavedTrack(trackId)) {
    void bridge
      .savedTracksSetLyrics(trackId, "found", candidate)
      .catch(() => false);
  }
}

export async function markLyricsChecked(trackId: string): Promise<void> {
  await audifyDb.updateLyricsChecked(trackId).catch(() => undefined);
}

export async function markLyricsStale(trackIds: string[]): Promise<void> {
  for (const trackId of trackIds) lyricsCache.delete(trackId);
  await audifyDb.markLyricsStale(trackIds);
}

export async function markAllLyricsStale(): Promise<void> {
  lyricsCache.clear();
  await audifyDb.markAllLyricsStale();
}

export async function hasStoredLyrics(trackId: string): Promise<boolean> {
  return Boolean(await audifyDb.getLyrics(trackId).catch(() => null));
}

export async function removeStoredLyrics(trackId: string): Promise<void> {
  lyricsCache.delete(trackId);
  await audifyDb.deleteLyrics(trackId);
}
