import { cn } from "@/shared/lib";
import type { ProfileBadge } from "@/shared/contracts";
import { badgeKindOf, type BadgeKind } from "../model/badgeKinds";
import beta from "./icons/beta.svg";
import betaLight from "./icons/beta-light.svg";
import booster from "./icons/booster.svg";
import boosterLight from "./icons/booster-light.svg";
import contributor from "./icons/contributor.svg";
import contributorLight from "./icons/contributor-light.svg";
import creator from "./icons/creator.svg";
import creatorLight from "./icons/creator-light.svg";
import designer from "./icons/designer.svg";
import designerLight from "./icons/designer-light.svg";
import moderator from "./icons/moderator.svg";
import moderatorLight from "./icons/moderator-light.svg";
import owner from "./icons/owner.svg";
import ownerLight from "./icons/owner-light.svg";
import patron from "./icons/patron.svg";
import patronLight from "./icons/patron-light.svg";
import role from "./icons/role.svg";
import roleLight from "./icons/role-light.svg";
import team from "./icons/team.svg";
import teamLight from "./icons/team-light.svg";
import "./badges.css";

/*
 * Discord-style badges: one gradient glyph per role, all in one filled strip.
 * The glyphs carry their own colours; a role without its own glyph gets the sparkles.
 * Drawn as images, so the gradients of the same badge twice on a page never clash.
 * Each has a light theme variant (the same drawing, darker colours: the pastels wash out
 * on white); badges.css shows the one of the theme.
 */
const BADGE_ICONS: Record<BadgeKind | "role", { dark: string; light: string }> =
  {
    owner: { dark: owner, light: ownerLight },
    team: { dark: team, light: teamLight },
    designer: { dark: designer, light: designerLight },
    moderator: { dark: moderator, light: moderatorLight },
    contributor: { dark: contributor, light: contributorLight },
    creator: { dark: creator, light: creatorLight },
    patron: { dark: patron, light: patronLight },
    booster: { dark: booster, light: boosterLight },
    beta: { dark: beta, light: betaLight },
    role: { dark: role, light: roleLight },
  };

interface AudifyBadgeProps {
  badge: ProfileBadge;
  /** px; leave it out inside a fitted strip to follow the text's cap height */
  size?: number;
  className?: string;
}

export function AudifyBadge({ badge, size, className }: AudifyBadgeProps) {
  const kind = badgeKindOf(badge.id);
  const icon = BADGE_ICONS[kind ?? "role"];

  return (
    <span
      data-tooltip={badge.name}
      aria-label={badge.name}
      role="img"
      className={cn(
        "audify-badge",
        kind ? `audify-badge--${kind}` : "audify-badge--role",
        className,
      )}
      style={
        size
          ? ({ "--badge-size": `${size}px` } as React.CSSProperties)
          : undefined
      }
    >
      <img
        className="audify-badge__light"
        src={icon.light}
        alt=""
        draggable={false}
      />
      <img
        className="audify-badge__dark"
        src={icon.dark}
        alt=""
        draggable={false}
      />
    </span>
  );
}

interface AudifyBadgesProps {
  badges: ProfileBadge[];
  /**
   * px per badge. Leave it out to make the strip exactly as tall as the
   * capitals of the text beside it: give the strip that text's font through
   * `className` and it sizes itself in `cap` units.
   */
  size?: number;
  className?: string;
}

export function AudifyBadges({ badges, size, className }: AudifyBadgesProps) {
  if (badges.length === 0) return null;

  return (
    <span
      className={cn("audify-badges", !size && "audify-badges--fit", className)}
    >
      {badges.map((badge) => (
        <AudifyBadge key={badge.id} badge={badge} size={size} />
      ))}
    </span>
  );
}
