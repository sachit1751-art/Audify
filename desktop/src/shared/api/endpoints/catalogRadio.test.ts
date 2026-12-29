import { beforeEach, describe, expect, it, vi } from "vitest";

const clientRadio = vi.fn();

vi.mock("../clientCatalog", () => ({
  clientCatalog: { getRadio: clientRadio },
}));

const { catalogApi } = await import("./catalog");

const track = (id: string) => ({
  id,
  title: id,
  artists: [{ id: null, name: "Artist" }],
});

describe("catalogApi.getRadio", () => {
  beforeEach(() => {
    clientRadio.mockReset();
  });

  it("uses YouTube Music radio and filters tracks already in playback history", async () => {
    clientRadio.mockResolvedValue({
      items: [track("youtube:one"), track("youtube:two")],
    });

    const result = await catalogApi.getRadio("youtube:seed", {
      history: ["youtube:two"],
      k: 5,
    });

    expect(clientRadio).toHaveBeenCalledWith("youtube:seed", 5);
    expect(result).toEqual({
      items: [track("youtube:one")],
      source: "youtube",
    });
  });

  it("returns an empty YouTube Music radio response without calling the retired API", async () => {
    clientRadio.mockResolvedValue({ items: [] });

    await expect(catalogApi.getRadio("youtube:seed")).resolves.toEqual({
      items: [],
      source: "youtube",
    });
    expect(clientRadio).toHaveBeenCalledWith("youtube:seed", undefined);
  });
});
