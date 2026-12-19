// The site navigation (spec 0006, R-4): only destinations that exist. Later specs add theirs.
export interface NavItem {
  label: string;
  href: string;
}

export const NAV: NavItem[] = [
  { label: 'Services', href: '/#services' },
  { label: 'About', href: '/#about' },
];

/** /status is linked from the footer only (spec 0006, R-6). */
export const FOOTER_NAV: NavItem[] = [...NAV, { label: 'Status', href: '/status' }];
