import { useEffect, useState } from "react";
import { AnimatePresence, motion } from "framer-motion";
import { isYoutubeSignedIn } from "@/shared/youtube";
import { useYoutubeSignInStore } from "@/features/youtube-auth";
import WindowControls from "@/features/navigation/ui/WindowControls";
import Button from "@/shared/ui/Button";
import LoginBrandPanel from "./LoginBrandPanel";
import {
  ProviderConnectionCard,
  ProviderConnectionStatus,
} from "./ProviderConnectionCard";

const SEEN_KEY = "audify_provider_setup_seen_v2";

export function ProviderSetupScreen() {
  const [open, setOpen] = useState(false);
  const [spotify, setSpotify] = useState(false);
  const [youtube, setYoutube] = useState(isYoutubeSignedIn());
  const [busy, setBusy] = useState<"spotify" | "youtube" | null>(null);
  const showYoutubeSignIn = useYoutubeSignInStore((state) => state.show);

  useEffect(() => {
    try {
      if (!localStorage.getItem(SEEN_KEY)) setOpen(true);
    } catch {
      // Setup is optional when browser storage is unavailable.
    }
    void window.audifyElectron?.spotifyAuth
      ?.status()
      .then(setSpotify)
      .catch(() => undefined);
    const stopSpotify =
      window.audifyElectron?.spotifyAuth?.onChange(setSpotify);
    const updateYoutube = () => setYoutube(isYoutubeSignedIn());
    window.addEventListener("youtube-auth:changed", updateYoutube);
    return () => {
      stopSpotify?.();
      window.removeEventListener("youtube-auth:changed", updateYoutube);
    };
  }, []);

  const finish = () => {
    try {
      localStorage.setItem(SEEN_KEY, "1");
    } catch {
      // Best effort; the app remains usable without persistence.
    }
    setOpen(false);
  };

  const connectSpotify = async () => {
    setBusy("spotify");
    try {
      await window.audifyElectron?.spotifyAuth?.connect();
    } finally {
      setBusy(null);
    }
  };

  const connectYoutube = () => {
    setBusy("youtube");
    showYoutubeSignIn("manual");
    window.setTimeout(() => setBusy(null), 900);
  };

  return (
    <AnimatePresence>
      {open ? (
        <motion.div
          className="fixed inset-0 z-[10000] bg-bg-canvas dark:bg-[#050506]"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2, ease: "easeOut" }}
          role="dialog"
          aria-modal="true"
          aria-labelledby="provider-setup-title"
        >
          <div className="relative flex h-full w-full overflow-hidden rounded-item border border-black/[0.06] dark:border-white/[0.06]">
            <WindowControls variant="glass" isFullscreen />
            <section className="relative z-10 grid h-full w-full grid-cols-1 md:grid-cols-[1.05fr_1fr]">
              <LoginBrandPanel />
              <main className="flex h-full min-h-0 w-full flex-col overflow-y-auto px-[28px] py-[28px] sm:px-[44px]">
                <div className="mx-auto my-auto flex w-full max-w-[360px] flex-col py-6">
                  <div className="mb-[22px]">
                    <p className="mb-[8px] text-[10px] font-[650] uppercase tracking-[0.16em] text-text-tertiary">
                      Welcome to Audify
                    </p>
                    <h1
                      id="provider-setup-title"
                      className="m-0 text-[25px] font-[650] leading-[1.12] tracking-[-0.035em] text-text-primary"
                    >
                      Connect your music.
                    </h1>
                    <p className="m-0 mt-[8px] max-w-[340px] text-[12px] leading-[1.55] text-text-tertiary">
                      Bring your music services into one place. Connect either
                      service, both, or skip this step and explore Audify.
                    </p>
                  </div>

                  <div
                    className="flex flex-col gap-[10px]"
                    aria-label="Music services"
                  >
                    <ProviderConnectionCard
                      provider="spotify"
                      connected={spotify}
                      busy={busy === "spotify"}
                      onAction={() => void connectSpotify()}
                    />
                    <ProviderConnectionCard
                      provider="youtube"
                      connected={youtube}
                      busy={busy === "youtube"}
                      onAction={connectYoutube}
                    />
                  </div>

                  {spotify || youtube ? (
                    <ProviderConnectionStatus>
                      {spotify && youtube
                        ? "Spotify and YouTube Music are connected."
                        : `${spotify ? "Spotify" : "YouTube Music"} is connected and ready.`}
                    </ProviderConnectionStatus>
                  ) : null}

                  <div className="mt-[22px] flex flex-col gap-[9px]">
                    <Button type="button" onClick={finish} className="w-full">
                      {spotify || youtube
                        ? "Continue to Audify"
                        : "Explore Audify"}
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={finish}
                      className="w-full text-[12px] text-text-tertiary"
                    >
                      {spotify || youtube
                        ? "Not now"
                        : "Continue without connecting"}
                    </Button>
                  </div>
                  <p className="m-0 mt-[13px] text-center text-[10px] leading-[1.5] text-text-tertiary">
                    No Audify account is required. You can manage these
                    connections later in Settings → Music services.
                  </p>
                </div>
              </main>
            </section>
          </div>
        </motion.div>
      ) : null}
    </AnimatePresence>
  );
}
