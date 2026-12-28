import { useCallback, useEffect, useRef, useState } from "react";
import { api, type ApiPlaylist } from "@/shared/api";
import {
  toAudifyPlaylistItem,
  type AudifyPlaylistSearchResultItem,
} from "./useSearchAll";

export type MixedPlaylistSearchItem =
  ApiPlaylist | AudifyPlaylistSearchResultItem;

export interface UseSearchPlaylistsOptions {
  enabled?: boolean;
  limit?: number;
  debounceMs?: number;
}

export interface UseSearchPlaylistsResult {
  playlists: MixedPlaylistSearchItem[];
  loading: boolean;
  hasLoaded: boolean;
  error: Error | null;
  partialWarning?: string;
  runNow: () => void;
}

function mixPlaylists(
  ytPlaylists: ApiPlaylist[],
  audifyPlaylists: AudifyPlaylistSearchResultItem[],
): MixedPlaylistSearchItem[] {
  if (audifyPlaylists.length === 0) return ytPlaylists;
  if (ytPlaylists.length === 0) return audifyPlaylists;
  // Interleave Audify public playlists with YouTube playlists
  const out: MixedPlaylistSearchItem[] = [];
  const max = Math.max(ytPlaylists.length, audifyPlaylists.length);
  for (let i = 0; i < max; i += 1) {
    if (i < audifyPlaylists.length) out.push(audifyPlaylists[i]);
    if (i < ytPlaylists.length) out.push(ytPlaylists[i]);
  }
  return out;
}

export function useSearchPlaylists(
  query: string,
  options: UseSearchPlaylistsOptions = {},
): UseSearchPlaylistsResult {
  const { enabled = true, debounceMs = 250 } = options;
  const [playlists, setPlaylists] = useState<MixedPlaylistSearchItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [hasLoaded, setHasLoaded] = useState(false);
  const [error, setError] = useState<Error | null>(null);
  const [partialWarning, setPartialWarning] = useState<string | undefined>();

  const latestRequestIdRef = useRef(0);
  const lastFetchedQueryRef = useRef("");
  const trimmed = query.trim();
  const shouldRunSearch = enabled && trimmed.length >= 2;

  const runRequest = useCallback(async (requestId: number, q: string) => {
    setLoading(true);
    try {
      const [ytRes, audifyRes] = await Promise.allSettled([
        api.search(q, "playlist"),
        api.searchPublicPlaylists(q, 10),
      ]);
      if (requestId !== latestRequestIdRef.current) return;

      const ytPlaylists =
        ytRes.status === "fulfilled"
          ? ytRes.value.items.filter(
              (it): it is ApiPlaylist => it.type === "playlist",
            )
          : [];
      const audifyPlaylists =
        audifyRes.status === "fulfilled"
          ? (audifyRes.value.items ?? []).map(toAudifyPlaylistItem)
          : [];

      setPlaylists(mixPlaylists(ytPlaylists, audifyPlaylists));
      setError(
        ytRes.status === "rejected" && audifyRes.status === "rejected"
          ? new Error(String(ytRes.reason))
          : null,
      );
      setPartialWarning(undefined);
      lastFetchedQueryRef.current = q;
      setHasLoaded(true);
    } catch (err) {
      if (requestId !== latestRequestIdRef.current) return;
      setPlaylists([]);
      setError(err instanceof Error ? err : new Error(String(err)));
      setPartialWarning(undefined);
      setHasLoaded(true);
    } finally {
      if (requestId === latestRequestIdRef.current) setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (trimmed.length < 2) {
      latestRequestIdRef.current += 1;
      setPlaylists([]);
      setHasLoaded(false);
      setLoading(false);
      setError(null);
      setPartialWarning(undefined);
      lastFetchedQueryRef.current = "";
      return;
    }

    if (!enabled) return;

    if (lastFetchedQueryRef.current === trimmed && playlists.length > 0) {
      setLoading(false);
      setHasLoaded(true);
      return;
    }

    setLoading(true);
    const requestId = ++latestRequestIdRef.current;
    const timer = setTimeout(() => {
      if (lastFetchedQueryRef.current === trimmed && playlists.length > 0) {
        setLoading(false);
        setHasLoaded(true);
        return;
      }
      void runRequest(requestId, trimmed);
    }, debounceMs);

    return () => {
      clearTimeout(timer);
    };
  }, [debounceMs, enabled, playlists.length, runRequest, trimmed]);

  const runNow = useCallback(() => {
    if (!shouldRunSearch) return;
    const requestId = ++latestRequestIdRef.current;
    void runRequest(requestId, trimmed);
  }, [runRequest, shouldRunSearch, trimmed]);

  return { playlists, loading, hasLoaded, error, partialWarning, runNow };
}
