// The colour pairings the site uses, declared next to _tokens.scss (spec 0003, Requirement 3;
// docs/design.md UX-14). Since spec 0006 each pair is checked in the dark and the light theme.
// A new foreground/background combination in the styles gets a line here.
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
  { fg: 'color-text', bg: 'color-surface', kind: 'text', use: 'text on surfaces, cards' },
  { fg: 'color-text', bg: 'color-raised', kind: 'text', use: 'text on raised surfaces' },
  { fg: 'color-muted', bg: 'color-bg', kind: 'text', use: 'lead text, descriptions' },
  { fg: 'color-muted', bg: 'color-surface', kind: 'text', use: 'status items, card text' },
  { fg: 'color-muted', bg: 'color-raised', kind: 'text', use: 'muted text on raised surfaces' },
  { fg: 'color-accent', bg: 'color-bg', kind: 'text', use: 'accent text, links' },
  { fg: 'color-accent', bg: 'color-surface', kind: 'text', use: 'skip link text' },
  { fg: 'color-accent', bg: 'color-bg', kind: 'non-text', use: 'focus outline on the page' },
  { fg: 'color-accent', bg: 'color-surface', kind: 'non-text', use: 'focus outline on surfaces' },
  { fg: 'color-accent', bg: 'color-raised', kind: 'non-text', use: 'focus outline on raised' },
  { fg: 'color-on-accent', bg: 'color-accent', kind: 'text', use: 'primary call to action' },
  { fg: 'color-border', bg: 'color-bg', kind: 'non-text', use: 'control and card borders' },
  { fg: 'color-border', bg: 'color-surface', kind: 'non-text', use: 'borders on surfaces' },
  { fg: 'color-text', bg: 'color-raised', kind: 'non-text', use: 'theme switch knob and glyph' },
  { fg: 'color-ok', bg: 'color-surface', kind: 'text', use: 'database up' },
  { fg: 'color-down', bg: 'color-surface', kind: 'text', use: 'database down' },
];
