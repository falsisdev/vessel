import { marked, Renderer } from 'marked';
import { DEVELOPER_DOCS } from './pages-developers';
import { GETTING_STARTED_DOCS } from './pages-getting-started';
import { USING_VESSEL_DOCS } from './pages-using-vessel';
import { DOC_SECTIONS, extractHeadings, headingSlug, type DocHeading, type DocPage } from './types';

export { DOC_SECTIONS, type DocHeading, type DocPage };

export const ALL_DOCS: DocPage[] = [
  ...GETTING_STARTED_DOCS,
  ...USING_VESSEL_DOCS,
  ...DEVELOPER_DOCS,
];

export function getDocBySlug(slug: string): DocPage | undefined {
  return ALL_DOCS.find((d) => d.slug === slug);
}

export function getDocsBySection() {
  return DOC_SECTIONS.map((section) => ({
    ...section,
    pages: ALL_DOCS.filter((d) => d.section === section.id),
  }));
}

export function getPrevNextDocs(slug: string): { prev: DocPage | null; next: DocPage | null } {
  const idx = ALL_DOCS.findIndex((d) => d.slug === slug);
  if (idx === -1) return { prev: null, next: null };
  return {
    prev: idx > 0 ? ALL_DOCS[idx - 1]! : null,
    next: idx < ALL_DOCS.length - 1 ? ALL_DOCS[idx + 1]! : null,
  };
}

export async function renderDocMarkdown(markdown: string): Promise<{
  html: string;
  headings: DocHeading[];
}> {
  const headings = extractHeadings(markdown);
  const renderer = new Renderer();
  renderer.heading = ({ tokens, depth }) => {
    const text = renderer.parser.parseInline(tokens);
    const id = headingSlug(text);
    return `<h${depth} id="${id}">${text}</h${depth}>\n`;
  };
  const html = await marked.parse(markdown, { gfm: true, breaks: false, renderer });
  return { html, headings };
}
