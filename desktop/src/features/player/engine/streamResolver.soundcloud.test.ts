import { afterEach, describe, expect, it, vi } from "vitest";
import type { SearchResult } from "@/shared/contracts";
import type { Track } from "@/shared/types";

const mocks = vi.hoisted(() => ({
  resolveDirectAudioStream: vi.fn(),
  searchRaw: vi.fn(),
}));

vi.mock("@/shared/youtube", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/shared/youtube")>();
  return {
    ...actual,
    resolveDirectAudioStream: mocks.resolveDirectAudioStream,
    searchRaw: mocks.searchRaw,
  };
});

import { resolvePlaybackStream } from "./streamResolver";
import { clearYoutubeStandInCache } from "./youtubeStandIn";

const directStream = {
  url: "https://rr1.googlevideo.com/videoplayback?itag=251",
  mimeType: "audio/webm",
  codec: "opus" as const,
  bitrate: 135_000,
  itag: 251,
  expiresAt: "2030-01-01T00:00:00.000Z",
};

function track(id: string): Track {
  return {
    id,
    title: "Blinding Lights",
    artists: "The Weeknd",
    durationMs: 200_000,
    coverUrl: "",
    playCount: 0,
  };
}

function searchTrack(): SearchResult {
  return {
    type: "track",
    id: "4NRXx6U8ABQ",
    title: "Blinding Lights",
    artists: [{ id: "UC_weeknd", name: "The Weeknd" }],
    durationMs: 200_040,
  };
}

afterEach(() => {
  vi.restoreAllMocks();
  mocks.resolveDirectAudioStream.mockReset();
  mocks.searchRaw.mockReset();
  clearYoutubeStandInCache();
});

describe("provider-only playback", () => {
  it("resolves non-YouTube track IDs through YouTube Music", async () => {
    mocks.searchRaw.mockResolvedValue([searchTrack()]);
    mocks.resolveDirectAudioStream.mockResolvedValue(directStream);

    const stream = await resolvePlaybackStream(track("sc:7"));

    expect(mocks.searchRaw).toHaveBeenCalled();
    expect(mocks.resolveDirectAudioStream).toHaveBeenCalledWith(
      "4NRXx6U8ABQ",
      { signal: undefined },
    );
    expect(stream).toMatchObject({
      url: directStream.url,
      source: "youtube",
      standIn: true,
    });
  });

  it("does not request a server-hosted audio plan", async () => {
    mocks.resolveDirectAudioStream.mockResolvedValue(directStream);

    await resolvePlaybackStream(track("dQw4w9WgXcQ"));

    expect(mocks.resolveDirectAudioStream).toHaveBeenCalledWith(
      "dQw4w9WgXcQ",
      { signal: undefined },
    );
  });
});
