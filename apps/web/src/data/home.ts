// The home page's text (spec 0006, R-5). One typed object, not page markup, so that a later spec can
// move it to the database and the admin panel without touching the page.
// DRAFT: written for spec 0006 and to be replaced by the owner before launch (specs/backlog.md).
// `numbers` stays empty until the owner gives true figures: the band is left out, never invented.

export interface HomeNumber {
  value: string;
  label: string;
}

export interface HomeService {
  title: string;
  description: string;
}

export interface HomeContent {
  hero: {
    headline: string;
    lead: string;
    cta: { label: string; href: string };
  };
  numbers: HomeNumber[];
  services: { heading: string; intro: string; items: HomeService[] };
  about: { heading: string; paragraphs: string[] };
}

export const home: HomeContent = {
  hero: {
    headline: 'Software built to hold up.',
    lead: 'I am Ata Umut Özsoy, a software engineer who designs and builds secure, reliable web systems, and writes about how they work.',
    cta: { label: 'See what I offer', href: '#services' },
  },
  numbers: [],
  services: {
    heading: 'Services',
    intro: 'Where I can help, from the first sketch to a system in production.',
    items: [
      {
        title: 'Web applications',
        description:
          'Server-rendered sites and APIs with Java, Spring Boot and Astro, built to be fast, accessible and easy to run.',
      },
      {
        title: 'Security-minded engineering',
        description:
          'Authentication, safe defaults and dependency hygiene designed in from the start, not bolted on at the end.',
      },
      {
        title: 'Guides and technical writing',
        description:
          'Clear write-ups of how things work and why, for teams that want to understand their systems.',
      },
    ],
  },
  about: {
    heading: 'About',
    paragraphs: [
      'I am a software engineer based in Istanbul. I like systems that are boring to operate: clear boundaries, honest tests and documentation that matches the code.',
      'This site is where I share projects, posts and guides as I build them.',
    ],
  },
};
