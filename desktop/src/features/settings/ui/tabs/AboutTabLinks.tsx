import type { ReactNode } from "react";
import {
  DiscordFill,
  GithubFill,
} from "@mingcute/react";
import { useTranslation } from "@/languages";

interface AboutLink {
  id: string;
  url: string;
  label: string;
  icon: ReactNode;
}

const openUrl = (url: string) =>
  window.open(url, "_blank", "noopener,noreferrer");

export function AboutTabLinks() {
  const { t } = useTranslation();

  const links: AboutLink[] = [
    {
      id: "discussions",
      url: "https://github.com/sachit1751-art/Audify/discussions",
      label: t("settings.about.telegram"),
      icon: <GithubFill size={17} />,
    },
    {
      id: "discord",
      url: "https://discord.gg/PUQ7BFryK",
      label: t("settings.about.discord"),
      icon: <DiscordFill size={17} />,
    },
    {
      id: "github",
      url: "https://github.com/sachit1751-art/Audify",
      label: t("settings.about.github"),
      icon: <GithubFill size={17} />,
    },
    {
      id: "releases",
      url: "https://github.com/sachit1751-art/Audify/releases/latest",
      label: t("settings.about.website"),
      icon: <GithubFill size={17} />,
    },
  ];

  return (
    <div className="flex flex-wrap items-center gap-[8px]">
      {links.map((link) => (
        <button
          key={link.id}
          type="button"
          onClick={() => openUrl(link.url)}
          className="flex h-[38px] items-center gap-[8px] rounded-item border-0 bg-fill px-[14px] text-label font-[500] text-text-primary transition-colors hover:bg-fill-hover"
        >
          {link.icon}
          {link.label}
        </button>
      ))}
    </div>
  );
}
