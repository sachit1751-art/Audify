import type {
  ResolvedAudioStream,
  TvAudioStream,
  TvProgressiveAudioStream,
} from "@/shared/youtube";
import type { Track } from "@/shared/types";

export type PlaybackSource = "youtube" | "youtube-tv" | "local";

interface PlaybackStreamFormat {
  mimeType: string;
  codec: string;
  bitrate: number;
  contentLength?: number;
  source?: PlaybackSource;
  standIn?: boolean;
  clientName?: string;
  tvAuth?: boolean;
  itag?: number;
  resolvedVideoId?: string;
}

export interface UrlPlaybackStream extends PlaybackStreamFormat {
  url: string;
  expiresAtMs: number | null;
  blob?: undefined;
  completed?: Promise<Blob>;
  needsFullSource?: () => boolean;
  release?: () => void;
}

export interface BufferedPlaybackStream extends PlaybackStreamFormat {
  blob: Blob;
  expiresAtMs: null;
  url?: undefined;
  completed?: undefined;
  needsFullSource?: undefined;
  release?: undefined;
}

export type PlaybackStream = UrlPlaybackStream | BufferedPlaybackStream;

export type PlayableTrack = Pick<
  Track,
  "id" | "title" | "artists" | "durationMs" | "artistList" | "audioVariant"
>;

function toTimestamp(value: string | null | undefined): number | null {
  if (!value) return null;
  const time = new Date(value).getTime();
  return Number.isFinite(time) ? time : null;
}

export function fromInnertubeStream(
  direct: ResolvedAudioStream,
): PlaybackStream {
  return {
    url: direct.url,
    source: "youtube",
    mimeType: direct.mimeType,
    codec: direct.codec,
    bitrate: direct.bitrate,
    itag: direct.itag,
    ...(direct.clientName ? { clientName: direct.clientName } : {}),
    tvAuth: false,
    expiresAtMs: toTimestamp(direct.expiresAt),
    ...(direct.contentLength ? { contentLength: direct.contentLength } : {}),
  };
}

export function fromTvStream(stream: TvAudioStream): PlaybackStream {
  return {
    blob: stream.blob,
    source: "youtube-tv",
    clientName: "TVHTML5",
    tvAuth: true,
    mimeType: stream.mimeType,
    codec: stream.codec,
    bitrate: stream.bitrate,
    contentLength: stream.contentLength,
    expiresAtMs: null,
  };
}

export function fromTvProgressiveStream(
  stream: TvProgressiveAudioStream,
): PlaybackStream {
  return {
    url: stream.url,
    source: "youtube-tv",
    clientName: "TVHTML5",
    tvAuth: true,
    mimeType: stream.mimeType,
    codec: stream.codec,
    bitrate: stream.bitrate,
    expiresAtMs: null,
    completed: stream.completed,
    needsFullSource: stream.needsFullSource,
    release: stream.release,
    ...(stream.contentLength ? { contentLength: stream.contentLength } : {}),
  };
}
