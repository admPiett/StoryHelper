import type { ElementKind } from '@/lib/api'
import type { RoleOption } from '@/lib/kinds'
import { KIND_LIST } from '@/lib/kinds'

/**
 * The pairs of kinds that can be linked, as the backend's ElementLinkType lists them: each pair's
 * roles, and how each role reads from either end. A link is stored once, from its source, but made,
 * changed and shown from both ends.
 *
 * In a pair whose ends are the same kind (organizations), the backend gives and takes each role as
 * seen from the element whose page it is: the same link is "Part of" on one page and "Parent of" on
 * the other. So its roles read the same from either end.
 */

export interface LinkRole {
  value: string
  /** As shown on the source's page, beside the target: "Lives at" on a character's page, beside a location. */
  sourceLabel: string
  /** As shown on the target's page, beside the source: "Home of" on a location's page, beside a character. */
  targetLabel: string
}

export interface LinkPair {
  source: ElementKind
  target: ElementKind
  roles: LinkRole[]
  defaultRole: string
  /** What the section on the source's page is for. */
  sourceDescription: string
  /** What the section on the target's page is for. */
  targetDescription: string
}

function role(value: string, sourceLabel: string, targetLabel: string): LinkRole {
  return { value, sourceLabel, targetLabel }
}

export const LINK_PAIRS: LinkPair[] = [
  {
    source: 'EVENT',
    target: 'CHARACTER',
    roles: [
      role('PARTICIPANT', 'Involves', 'Takes part in'),
      role('CAUSE', 'Caused by', 'Causes'),
      role('WITNESS', 'Witnessed by', 'Witnesses'),
      role('DIES', 'Death of', 'Dies in'),
    ],
    defaultRole: 'PARTICIPANT',
    sourceDescription: 'Who takes part, causes it, sees it or dies in it.',
    targetDescription: 'Events they take part in, cause, witness or die in.',
  },
  {
    source: 'EVENT',
    target: 'LOCATION',
    roles: [role('HAPPENS_AT', 'Happens at', 'Scene of')],
    defaultRole: 'HAPPENS_AT',
    sourceDescription: 'Where it happens.',
    targetDescription: 'Events that happen here.',
  },
  {
    source: 'OBJECT',
    target: 'CHARACTER',
    roles: [
      role('OWNER', 'Owner', 'Owns'),
      role('CARRIER', 'Carrier', 'Carries'),
      role('CREATOR', 'Creator', 'Made'),
      role('HANDLER', 'Rider/handler', 'Rides/handles'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'OWNER',
    sourceDescription: 'Who owns, carries, made or looks after it. An object can have several owners over time.',
    targetDescription: 'What they own, carry, made or look after.',
  },
  {
    source: 'CHARACTER',
    target: 'LOCATION',
    roles: [
      role('HOME', 'Lives at', 'Home of'),
      role('BIRTHPLACE', 'Born in', 'Birthplace of'),
      role('RULES', 'Rules', 'Ruled by'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'HOME',
    sourceDescription: 'Where they live, were born or rule.',
    targetDescription: 'Who lives here, was born here or rules it.',
  },
  {
    source: 'OBJECT',
    target: 'LOCATION',
    roles: [
      role('KEPT_AT', 'Kept at', 'Keeps'),
      role('MADE_AT', 'Made at', 'Made here'),
      role('FOUND_AT', 'Found at', 'Found here'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'KEPT_AT',
    sourceDescription: 'Where it’s kept, was made or was found.',
    targetDescription: 'What’s kept, made or found here.',
  },
  {
    source: 'OBJECT',
    target: 'EVENT',
    roles: [
      role('USED_IN', 'Used in', 'Uses'),
      role('MADE_IN', 'Made in', 'Makes'),
      role('LOST_IN', 'Lost in', 'Loses'),
      role('DESTROYED_IN', 'Destroyed in', 'Destroys'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'USED_IN',
    sourceDescription: 'Events it’s used, made, lost or destroyed in.',
    targetDescription: 'Objects used, made, lost or destroyed in it.',
  },
  {
    source: 'CHARACTER',
    target: 'ORGANIZATION',
    roles: [
      role('MEMBER', 'Member of', 'Member'),
      role('LEADER', 'Leads', 'Leader'),
      role('FOUNDER', 'Founded', 'Founder'),
      role('AGENT', 'Agent of', 'Agent'),
      role('ENEMY', 'Enemy of', 'Enemy'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'MEMBER',
    sourceDescription: 'Organizations they belong to, lead, founded, work for or fight.',
    targetDescription: 'Its members, leaders and founders, those who work for it, and its enemies.',
  },
  {
    source: 'ORGANIZATION',
    target: 'LOCATION',
    roles: [
      role('LOCATED_AT', 'Located at', 'Site of'),
      role('LOCATED_WITHIN', 'Located within', 'Home to'),
      role('BASED_AT', 'Based at', 'Headquarters of'),
      role('CONTROLS', 'Controls', 'Controlled by'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'LOCATED_AT',
    sourceDescription: 'Where it is, where it’s based and what it controls.',
    targetDescription: 'Organizations found, based or in control here.',
  },
  {
    source: 'ORGANIZATION',
    target: 'EVENT',
    roles: [
      role('INVOLVED', 'Involved in', 'Involves'),
      role('MAJOR_PARTICIPANT', 'Major participant in', 'Major participant'),
      role('CAUSED', 'Caused', 'Caused by'),
      role('FOUNDED_IN', 'Founded in', 'Founds'),
      role('DISSOLVED_IN', 'Dissolved in', 'Dissolves'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'INVOLVED',
    sourceDescription: 'Events it takes part in or causes, and those it’s founded or dissolved in.',
    targetDescription: 'Organizations that take part in it or cause it, or are founded or dissolved in it.',
  },
  {
    source: 'ORGANIZATION',
    target: 'OBJECT',
    roles: [
      role('OWNER', 'Owns', 'Owned by'),
      role('CREATOR', 'Made', 'Made by'),
      role('USER', 'Uses', 'Used by'),
      role('SEEKER', 'Seeks', 'Sought by'),
      role('GUARDIAN', 'Guards', 'Guarded by'),
      role('SYMBOL', 'Symbolised by', 'Symbol of'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'OWNER',
    sourceDescription: 'What it owns, made, uses, seeks or guards, and its symbols.',
    targetDescription: 'Organizations that own, made, use, seek or guard it, or have it as their symbol.',
  },
  {
    source: 'ORGANIZATION',
    target: 'ORGANIZATION',
    roles: [
      role('PART_OF', 'Part of', 'Part of'),
      role('PARENT_OF', 'Parent of', 'Parent of'),
      role('ALLY', 'Allied with', 'Allied with'),
      role('ENEMY', 'Enemy of', 'Enemy of'),
      role('RIVAL', 'Rival of', 'Rival of'),
      role('SUCCESSOR_OF', 'Successor of', 'Successor of'),
      role('PREDECESSOR_OF', 'Predecessor of', 'Predecessor of'),
      role('OTHER', 'Other', 'Other'),
    ],
    defaultRole: 'PART_OF',
    sourceDescription: 'What it’s part of and what’s part of it, its allies, enemies and rivals, and what it followed or was followed by.',
    targetDescription: 'What it’s part of and what’s part of it, its allies, enemies and rivals, and what it followed or was followed by.',
  },
]

/** One kind of link as an element of a kind sees it: the other kind, and the roles as they read from this end. */
export interface LinkSide {
  other: ElementKind
  roles: RoleOption[]
  defaultRole: string
  description: string
}

/** The pair linking two kinds, in either order; undefined if they can't be linked. */
export function linkPair(a: ElementKind, b: ElementKind): LinkPair | undefined {
  return LINK_PAIRS.find((pair) => (pair.source === a && pair.target === b) || (pair.source === b && pair.target === a))
}

/** How an element of the kind sees its link to another kind; undefined if they can't be linked. */
export function linkSide(kind: ElementKind, other: ElementKind): LinkSide | undefined {
  const pair = linkPair(kind, other)
  if (!pair) return undefined
  const fromSource = pair.source === kind
  return {
    other,
    roles: pair.roles.map((option) => ({ value: option.value, label: fromSource ? option.sourceLabel : option.targetLabel })),
    defaultRole: pair.defaultRole,
    description: fromSource ? pair.sourceDescription : pair.targetDescription,
  }
}

/** Every kind an element of the kind can be linked to, in the order the pages show kinds. */
export function linkSides(kind: ElementKind): LinkSide[] {
  return KIND_LIST.map((other) => linkSide(kind, other.kind)).filter((side): side is LinkSide => side !== undefined)
}
