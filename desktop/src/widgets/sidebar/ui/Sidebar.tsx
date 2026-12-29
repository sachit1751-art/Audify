import { memo } from "react";
import { Link } from "react-router-dom";
import logo from "@/assets/logo.svg";
import { ProfileModalTestButton } from "@/features/profile";
import { SidebarStatusBadge } from "@/features/connectivity";
import { SidebarLibrary } from "./SidebarLibrary";
import { SidebarNavItems } from "./SidebarNavItems";
import { SidebarSettingsButton } from "./SidebarSettingsButton";

export interface SidebarProps {
  searchOpen: boolean;
  onSearchToggle: () => void;
}

function Sidebar({ searchOpen, onSearchToggle }: SidebarProps) {
  return (
    <div className="h-full w-[56px] flex flex-col items-center gap-[6px]">
      {/* one panel for nav and library; hugs its content and scrolls the
          library once it reaches the avatar */}
      <div className="w-full min-h-0 flex flex-col">
        <nav className="shrink-0 flex flex-col items-center gap-[8px] pt-[11px] pb-[14px]">
          <Link
            to="/"
            aria-label="Audify"
            draggable={false}
            className="mb-[9px] flex items-center justify-center cursor-pointer active:scale-95 transition-transform"
          >
            <img
              src={logo}
              alt="Audify"
              draggable={false}
              className="h-[26px] w-[26px] select-none object-contain"
            />
          </Link>
          <SidebarNavItems
            searchOpen={searchOpen}
            onSearchToggle={onSearchToggle}
          />
          <SidebarSettingsButton />
        </nav>

        <SidebarLibrary />
      </div>

      {/* 40px avatar in the 52px column: 6px from the sides and the bottom,
          so 12px from the window's left and bottom edges alike */}
      <div className="mt-auto shrink-0 flex flex-col items-center pb-[6px]">
        <SidebarStatusBadge />
        <ProfileModalTestButton />
      </div>
    </div>
  );
}

export default memo(Sidebar);
