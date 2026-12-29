import AppFrame from "@/features/navigation/ui/AppFrame";

export function AuthLock({ children }: { children: React.ReactNode }) {
  // Desktop provider sessions are managed by their respective music providers.
  // Do not initialize or refresh a separate application account during startup.
  return <AppFrame>{children}</AppFrame>;
}

export default AuthLock;
