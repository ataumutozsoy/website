// The colour pairings the site uses, declared next to _tokens.scss (spec 0003, Requirement 3;
// docs/design.md UX-14). A new foreground/background combination in the styles gets a line here.
// kind: 'text' needs 4.5:1; 'large-text' (≥ 24 px, or ≥ 18.66 px bold) and 'non-text' need 3:1.

export type PairKind = 'text' | 'large-text' | 'non-text';

export interface ContrastPair {
  fg: string;
  bg: string;
  kind: PairKind;
  /** Where the pairing is used. */
  use: string;
}

export const CONTRAST_PAIRS: ContrastPair[] = [
  { fg: 'color-text', bg: 'color-bg', kind: 'text', use: 'body text' },
  { fg: 'color-text', bg: 'color-surface', kind: 'text', use: 'text on surfaces' },
  { fg: 'color-muted', bg: 'color-bg', kind: 'text', use: 'tagline, status line' },
  { fg: 'color-muted', bg: 'color-surface', kind: 'text', use: 'status items' },
  { fg: 'color-accent', bg: 'color-bg', kind: 'text', use: 'hero accent' },
  { fg: 'color-accent', bg: 'color-surface', kind: 'text', use: 'skip link text' },
  { fg: 'color-accent', bg: 'color-bg', kind: 'non-text', use: 'skip link focus outline' },
  { fg: 'color-ok', bg: 'color-surface', kind: 'text', use: 'database up' },
  { fg: 'color-down', bg: 'color-surface', kind: 'text', use: 'database down' },
];
