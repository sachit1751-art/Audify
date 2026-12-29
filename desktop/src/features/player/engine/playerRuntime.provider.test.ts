import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Track } from "@/shared/types";

const mocks = vi.hoisted(() => ({ resolvePlaybackStream: vi.fn() }));

vi.mock("./streamResolver", () => ({
  resolvePlaybackStream: mocks.resolvePlaybackStream,
}));

import { playerRuntime } from "./playerRuntime";

function track(id: string): Track {
  return {
    id,
    title: "Provider Track",
    artists: "Artist",
    durationMs: 173_000,
    coverUrl: "",
    playCount: 0,
  };
}

function bufferedStream(bytes: number[]) {
  return {
    blob: new Blob([new Uint8Array(bytes)], { type: "audio/webm" }),
    mimeType: "audio/webm",
    codec: "opus",
    bitrate: 160_000,
    expiresAtMs: null,
    contentLength: bytes.length,
    source: "youtube" as const,
  };
}

beforeEach(() => {
  const audio = (playerRuntime as any).audio as HTMLAudioElement;
  Object.defineProperty(audio, "readyState", {
    value: 4,
    configurable: true,
  });
  vi.spyOn(URL, "createObjectURL")
    .mockReturnValueOnce("blob:first")
    .mockReturnValueOnce("blob:second");
  vi.spyOn(URL, "revokeObjectURL").mockImplementation(() => undefined);
  vi.spyOn(HTMLMediaElement.prototype, "play").mockResolvedValue();
});

afterEach(() => {
  vi.restoreAllMocks();
  mocks.resolvePlaybackStream.mockReset();
});

describe("PlayerRuntime provider stream handoff", () => {
  it("keeps the previous source attached while the next provider stream resolves", async () => {
    mocks.resolvePlaybackStream.mockResolvedValueOnce(bufferedStream([1]));
    const firstTrack = track("youtube:first");
    await playerRuntime!.loadAndPlay(firstTrack);

    const audio = (playerRuntime as any).audio as HTMLAudioElement;
    expect(audio.getAttribute("src")).toBe("blob:first");
    expect(playerRuntime!.hasLoadedSourceFor(firstTrack.id)).toBe(true);

    let release!: (value: unknown) => void;
    mocks.resolvePlaybackStream.mockReturnValueOnce(
      new Promise((resolve) => (release = resolve)),
    );
    const nextTrack = track("youtube:second");
    const pending = playerRuntime!.loadAndPlay(nextTrack);
    await Promise.resolve();

    expect(audio.getAttribute("src")).toBe("blob:first");
    expect(playerRuntime!.hasLoadedSourceFor(nextTrack.id)).toBe(false);

    release(bufferedStream([2]));
    await pending;

    expect(audio.getAttribute("src")).toBe("blob:second");
    expect(playerRuntime!.hasLoadedSourceFor(nextTrack.id)).toBe(true);
    expect(URL.revokeObjectURL).toHaveBeenCalledWith("blob:first");
  });
});
