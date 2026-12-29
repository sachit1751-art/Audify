import { innertubeCatalog } from "@/shared/youtube";
import {
  isSameRecording,
  recordingProfile,
} from "@/shared/media/matching/sameRecording";
import type {
  SearchResult,
  AlbumDetails,
  ArtistDetails,
  CatalogPlaylistDetails,
  RadioResponse,
  SearchResponse,
  SearchType,
  Track,
  TrackDetails,
} from "@/shared/contracts";

type TrackResult = Extract<SearchResult, { type: "track" }>;

export function withoutRepeatedRecordings(
  items: SearchResult[],
): SearchResult[] {
  const kept: TrackResult[] = [];
  return items.filter((item) => {
    if (item.type !== "track") return true;
    const profile = recordingProfile(item);
    if (kept.some((track) => isSameRecording(profile, track))) return false;
    kept.push(item);
    return true;
  });
}

// YouTube Music is the sole online catalog and playback source.
export const clientCatalog = {
  async search(query: string, type: SearchType): Promise<SearchResponse> {
    return {
      items: withoutRepeatedRecordings(
        await innertubeCatalog.search(query, type),
      ),
    };
  },
  getTrack(id: string): Promise<TrackDetails> {
    return innertubeCatalog.getTrack(id);
  },
  async getTracks(ids: string[]): Promise<Map<string, Track>> {
    const tracks = await innertubeCatalog
      .getTracks(ids.filter((id) => !id.startsWith("sc:")))
      .catch(() => []);
    return new Map(tracks.map((track) => [track.id, track]));
  },
  getRadio(id: string, k: number | undefined): Promise<RadioResponse> {
    return innertubeCatalog.getRadio(id, { k });
  },
  getAlbum(id: string): Promise<AlbumDetails> {
    return innertubeCatalog.getAlbum(id);
  },
  getArtistImage(id: string): Promise<string | undefined> {
    return innertubeCatalog.getArtistImage(id).catch(() => undefined);
  },
  getArtist(id: string): Promise<ArtistDetails> {
    return innertubeCatalog.getArtist(id);
  },
  getPlaylist(id: string): Promise<CatalogPlaylistDetails> {
    return innertubeCatalog.getPlaylist(id);
  },
};
