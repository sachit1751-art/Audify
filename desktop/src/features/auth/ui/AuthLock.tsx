import { useEffect } from "react";
import { useAuthStore } from "../store/authStore";
import { getAuthSession } from "@/shared/api";
import AppFrame from "@/features/navigation/ui/AppFrame";

export function AuthLock({ children }: { children: React.ReactNode }) {
  const initialize = useAuthStore((state) => state.initialize);

  useEffect(() => {
    void initialize();
  }, [initialize]);

  useEffect(() => {
    const syncExpiredSession = () => {
      if (!getAuthSession()) void initialize();
    };
    window.addEventListener("auth:changed", syncExpiredSession);
    return () => window.removeEventListener("auth:changed", syncExpiredSession);
  }, [initialize]);

  // Audify's core listening experience is guest-accessible. The optional
  // Audify account session is still initialized for account-backed features,
  // but it must never gate the player or library.
  return <AppFrame>{children}</AppFrame>;
}

export default AuthLock;
