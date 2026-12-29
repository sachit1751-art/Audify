import { MenuSelect } from "@/shared/ui";
import { useTranslation, LOCALE_OPTIONS } from "@/languages";
import logo from "@/assets/audify-icon.png";
import { DitheredAudifyArt } from "./DitheredAudifyArt";

export function LoginBrandPanel() {
  const { locale, setLocale, t } = useTranslation();

  return (
    <aside className="relative hidden h-full flex-col justify-between overflow-hidden p-[28px] md:flex">
      <DitheredAudifyArt />

      <div className="relative z-10 flex items-center">
        <img
          src={logo}
          alt="Audify"
          width={28}
          height={28}
          draggable={false}
          className="theme-logo h-[28px] w-[28px] object-contain select-none"
        />
      </div>

      <div className="relative z-10 w-fit">
        <MenuSelect
          options={LOCALE_OPTIONS}
          value={locale}
          onChange={setLocale}
          side="top"
          align="start"
          className="min-w-[132px] bg-bg-panel/90 backdrop-blur-2xl hover:bg-bg-panel"
          aria-label={t("login.select_language")}
        />
      </div>
    </aside>
  );
}

export default LoginBrandPanel;
