import { useEffect, useState } from "react";
import { isYoutubeSignedIn, signOutYoutube } from "@/shared/youtube";
import { useYoutubeSignInStore } from "@/features/youtube-auth";
import { ProviderConnectionCard } from "@/features/auth/ui/ProviderConnectionCard";

type SpotifyBridge = NonNullable<Window["audifyElectron"]>["spotifyAuth"];

export function ProviderConnectionsTab() {
  const [spotify, setSpotify] = useState(false);
  const [youtube, setYoutube] = useState(isYoutubeSignedIn());
  const [busy, setBusy] = useState<"spotify" | "youtube" | null>(null);
  const showYoutubeSignIn = useYoutubeSignInStore((state) => state.show);

  const refresh = async () => {
    const bridge: SpotifyBridge | undefined =
      window.audifyElectron?.spotifyAuth;
    setSpotify(bridge ? await bridge.status().catch(() => false) : false);
    setYoutube(isYoutubeSignedIn());
  };

  useEffect(() => {
    void refresh();
    const update = () => void refresh();
    window.addEventListener("youtube-auth:changed", update);
    const stopSpotify =
      window.audifyElectron?.spotifyAuth?.onChange(setSpotify);
    return () => {
      window.removeEventListener("youtube-auth:changed", update);
      stopSpotify?.();
    };
  }, []);

  const spotifyAction = async () => {
    setBusy("spotify");
    try {
      const bridge = window.audifyElectron?.spotifyAuth;
      if (spotify) await bridge?.disconnect();
      else await bridge?.connect();
      await refresh();
    } finally {
      setBusy(null);
    }
  };

  const youtubeAction = async () => {
    setBusy("youtube");
    try {
      if (youtube) {
        await signOutYoutube();
        setYoutube(false);
      } else {
        showYoutubeSignIn("manual");
      }
    } finally {
      window.setTimeout(() => setBusy(null), 900);
    }
  };

  return (
    <div className="flex flex-col gap-[10px]">
      <ProviderConnectionCard
        provider="spotify"
        connected={spotify}
        busy={busy === "spotify"}
        actionLabel={spotify ? "Disconnect" : "Connect"}
        onAction={() => void spotifyAction()}
      />
      <ProviderConnectionCard
        provider="youtube"
        connected={youtube}
        busy={busy === "youtube"}
        actionLabel={youtube ? "Disconnect" : "Connect"}
        onAction={() => void youtubeAction()}
      />
      <p className="m-0 mt-[8px] text-caption leading-[1.5] text-text-tertiary">
        These are music-service connections. They do not create or require an
        Audify account.
      </p>
    </div>
  );
}
