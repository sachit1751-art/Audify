import { describe, expect, it } from "vitest";
import { findDeeplinkArg, parseDeeplink } from "./deeplink";

describe("parseDeeplink", () => {
  it("accepts real share targets", () => {
    expect(
      parseDeeplink("audify://artist?id=UCGtGpOIGHfRu1KYL9pi-mNQ"),
    ).toEqual({
      type: "artist",
      id: "UCGtGpOIGHfRu1KYL9pi-mNQ",
    });
    expect(parseDeeplink("audify://album?id=MPREb_xCxkOKReFZv")).toEqual({
      type: "album",
      id: "MPREb_xCxkOKReFZv",
    });
    expect(
      parseDeeplink(
        "audify://playlist?id=VLPLD8jNKEyHYB2DHh5vXSI4USLFo29vzUYl",
      ),
    ).toEqual({ type: "playlist", id: "VLPLD8jNKEyHYB2DHh5vXSI4USLFo29vzUYl" });
    expect(parseDeeplink("audify://track?id=RGdkabupfPI")).toEqual({
      type: "track",
      id: "RGdkabupfPI",
    });
  });

  it("rejects the retired Liner scheme", () => {
    expect(parseDeeplink("liner://track?id=RGdkabupfPI")).toBeNull();
  });

  it("accepts a profile by username and nothing else", () => {
    expect(parseDeeplink("audify://profile?id=vlad_01")).toEqual({
      type: "profile",
      id: "vlad_01",
    });
    expect(parseDeeplink("audify://profile?id=Vlad")).toBeNull();
    expect(parseDeeplink("audify://profile?id=ab")).toBeNull();
    expect(parseDeeplink("audify://profile?id=a%20b")).toBeNull();
    expect(parseDeeplink("audify://profile?id=../etc")).toBeNull();
    expect(parseDeeplink("audify://profile?id=vlad&id=nik")).toBeNull();
  });

  it("accepts soundcloud track ids", () => {
    expect(parseDeeplink("audify://track?id=sc%3A123456")).toEqual({
      type: "track",
      id: "sc:123456",
    });
    expect(parseDeeplink("audify://track?id=sc:0123")).toBeNull();
    expect(parseDeeplink("audify://track?id=sc:")).toBeNull();
    expect(parseDeeplink("audify://track?id=yt:RGdkabupfPI")).toBeNull();
  });

  it("accepts artist names used when a track has no channel id", () => {
    expect(parseDeeplink("audify://artist?id=LATIN%20MAFIA")).toEqual({
      type: "artist",
      id: "LATIN MAFIA",
    });
  });

  it("rejects smuggled urls", () => {
    expect(parseDeeplink("https://evil.com")).toBeNull();
    expect(parseDeeplink("javascript:alert(1)")).toBeNull();
    expect(parseDeeplink("audify://artist?id=LATIN%20MAFIA%0A")).toBeNull();
    expect(
      parseDeeplink("audify://artist?id=UCaaaaaaaaaaaaaaaaaaaaaa&x=1&y=2"),
    ).toEqual({
      type: "artist",
      id: "UCaaaaaaaaaaaaaaaaaaaaaa",
    });
    expect(
      parseDeeplink(
        "audify://artist?id=UCaaaaaaaaaaaaaaaaaaaaaa&id=UCbbbbbbbbbbbbbbbbbbbbbb",
      ),
    ).toBeNull();
    expect(parseDeeplink("audify://artist")).toBeNull();
    expect(parseDeeplink("audify://evil?id=RGdkabupfPI")).toBeNull();
    expect(parseDeeplink("audify://track?id=RGdkabupfPIextra")).toBeNull();
    expect(
      parseDeeplink("audify://artist?id=ABaaaaaaaaaaaaaaaaaaaaaa"),
    ).toBeNull();
    expect(
      parseDeeplink("audify://artist?id=UCaaa/../../../../etc"),
    ).toBeNull();
    expect(parseDeeplink("not a url")).toBeNull();
  });

  it("finds the deeplink arg anywhere in argv", () => {
    expect(
      findDeeplinkArg(["/usr/bin/liner", "audify://track?id=RGdkabupfPI"]),
    ).toBe("audify://track?id=RGdkabupfPI");
    expect(findDeeplinkArg(["/usr/bin/liner", "--no-sandbox"])).toBeUndefined();
  });
});
