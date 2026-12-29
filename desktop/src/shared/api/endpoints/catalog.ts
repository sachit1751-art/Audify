import { clientCatalog } from "../clientCatalog";
import type {
  AlbumDetails,
  ArtistDetails,
  CatalogPlaylistDetails,
  RadioResponse,
  SearchResponse,
  SearchType,
  TrackDetails,
} from "@/shared/contracts";

export type RadioSource = "youtube";
export type RadioResult = RadioResponse & { source: RadioSource };

// Catalog discovery and radio are resolved directly through YouTube Music.
// Catalog requests are served directly by the configured catalog provider.
export const catalogApi = {
  search(q: string, type: SearchType = "all"): Promise<SearchResponse> {
    return clientCatalog.search(q, type);
  },
  getTrack(id: string): Promise<TrackDetails> {
    return clientCatalog.getTrack(id);
  },
  async getRadio(
    id: string,
    options?: { history?: string[]; k?: number },
  ): Promise<RadioResult> {
    const excluded = new Set(options?.history ?? []);
    const response = await clientCatalog.getRadio(id, options?.k);
    return {
      items: response.items.filter((item) => !excluded.has(item.id)),
      source: "youtube",
    };
  },
  getAlbum(id: string): Promise<AlbumDetails> {
    return clientCatalog.getAlbum(id);
  },
  getArtistImage(id: string): Promise<string | undefined> {
    return clientCatalog.getArtistImage(id);
  },
  getArtist(id: string): Promise<ArtistDetails> {
    return clientCatalog.getArtist(id);
  },
  getPlaylist(id: string): Promise<CatalogPlaylistDetails> {
    return clientCatalog.getPlaylist(id);
  },
};
