import type { ReactNode } from "react";
import { CheckCircleFill, SpotifyFill, YoutubeFill } from "@mingcute/react";
import Button from "@/shared/ui/Button";

export type MusicProvider = "spotify" | "youtube";

export function ProviderConnectionCard({
  provider,
  connected,
  busy = false,
  onAction,
  actionLabel,
}: {
  provider: MusicProvider;
  connected: boolean;
  busy?: boolean;
  onAction: () => void;
  actionLabel?: string;
}) {
  const spotify = provider === "spotify";
  const Icon = spotify ? SpotifyFill : YoutubeFill;
  const name = spotify ? "Spotify" : "YouTube Music";
  const accent = spotify ? "#1DB954" : "#FF5252";
  const description = connected
    ? spotify
      ? "Spotify is connected on this device."
      : "Your Google account is connected."
    : spotify
      ? "Connect your Spotify account to use Spotify-backed features."
      : "Continue with Google to connect your YouTube Music library.";

  return (
    <div
      className="group flex items-center gap-[13px] rounded-[15px] border border-border-alpha-14 bg-bg-panel/70 px-[14px] py-[13px] transition-colors hover:bg-bg-panel"
      style={{ borderColor: `${accent}35` }}
    >
      <span
        className="flex h-[42px] w-[42px] shrink-0 items-center justify-center rounded-[13px]"
        style={{ color: accent, backgroundColor: `${accent}18` }}
      >
        <Icon size={22} />
      </span>
      <span className="flex min-w-0 flex-1 flex-col gap-[3px]">
        <span className="text-[13px] font-[600] leading-[18px] text-text-primary">
          {name}
        </span>
        <span className="text-[11px] leading-[16px] text-text-tertiary">
          {description}
        </span>
      </span>
      <Button
        type="button"
        size="sm"
        variant={connected ? "secondary" : "primary"}
        disabled={busy || (connected && !actionLabel)}
        onClick={onAction}
        className="min-w-[92px] shrink-0 px-[12px] text-[11px] font-[600]"
      >
        {busy
          ? "Please wait…"
          : (actionLabel ?? (connected ? "Connected" : "Connect"))}
      </Button>
    </div>
  );
}

export function ProviderConnectionStatus({
  children,
}: {
  children: ReactNode;
}) {
  return (
    <div className="mt-[13px] flex items-center gap-[7px] text-[11px] leading-[16px] text-text-secondary">
      <CheckCircleFill size={14} className="shrink-0 text-text-secondary" />
      <span>{children}</span>
    </div>
  );
}
