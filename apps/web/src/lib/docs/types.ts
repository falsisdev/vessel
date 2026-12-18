export type DocSectionId = 'getting-started' | 'using-vessel' | 'developers';

export interface DocPage {
  slug: string;
  section: DocSectionId;
  title: string;
  shortTitle?: string;
  summary: string;
  readTime: string;
  markdown: string;
}

export interface DocHeading {
  id: string;
  text: string;
  depth: 2 | 3;
}

export const DOC_SECTIONS: Array<{ id: DocSectionId; label: string; description: string }> = [
  {
    id: 'getting-started',
    label: 'Getting Started',
    description: 'Core architecture principles, platform installers, and local storage layout.',
  },
  {
    id: 'using-vessel',
    label: 'Using Vessel',
    description: 'Player controls, Debrid & P2P streaming, Live TV, offline downloads, and sync.',
  },
  {
    id: 'developers',
    label: 'Extensions & Developers',
    description: 'Shortcodes, Stremio v3 compatibility, Plugin SDK, and Rust engine crates.',
  },
];

export function headingSlug(text: string): string {
  return text
    .toLowerCase()
    .replace(/<[^>]+>/g, '')
    .replace(/[`*_~]/g, '')
    .replace(/[^a-z0-9\s-]/g, '')
    .trim()
    .replace(/\s+/g, '-');
}

export function extractHeadings(markdown: string): DocHeading[] {
  const headings: DocHeading[] = [];
  let inCodeBlock = false;
  for (const line of markdown.split('\n')) {
    if (line.trim().startsWith('```')) {
      inCodeBlock = !inCodeBlock;
      continue;
    }
    if (inCodeBlock) continue;
    const match = /^(#{2,3})\s+(.+)$/.exec(line.trim());
    if (!match) continue;
    const depth = match[1]!.length as 2 | 3;
    const rawText = match[2]!.replace(/[`*_]/g, '').trim();
    headings.push({
      id: headingSlug(rawText),
      text: rawText,
      depth,
    });
  }
  return headings;
}
