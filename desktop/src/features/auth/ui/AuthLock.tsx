import AppFrame from "@/features/navigation/ui/AppFrame";

export function AuthLock({ children }: { children: React.ReactNode }) {
  // Desktop provider sessions are independent of the retired Liner account.
  // Do not initialize or refresh an Audify/Liner account during app startup.
  return <AppFrame>{children}</AppFrame>;
}

export default AuthLock;
