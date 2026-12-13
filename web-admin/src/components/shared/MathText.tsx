import * as React from 'react';
import katex from 'katex';
import 'katex/dist/katex.min.css';
import { cn } from '@/lib/cn';

const MD_SEPARATOR_RE = /^\|?(?:\s*:?-{3,}:?\s*\|)+\s*:?-{3,}:?\s*\|?$/;

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function renderInlineLatex(text: string, preserveNewlines = true): string {
  if (!text) return '';

  // Tách block $$...$$ và inline $...$ trước, escape HTML phần văn bản thường
  const tokenRegex = /(\$\$[\s\S]+?\$\$|\$(?:\\.|[^$\n])+?\$)/g;
  const parts: string[] = [];
  let lastIndex = 0;
  let match: RegExpExecArray | null;

  const formatPlain = (plain: string) => {
    const escaped = escapeHtml(plain);
    return preserveNewlines ? escaped.replace(/\n/g, '<br />') : escaped;
  };

  while ((match = tokenRegex.exec(text)) !== null) {
    if (match.index > lastIndex) {
      parts.push(formatPlain(text.slice(lastIndex, match.index)));
    }
    const token = match[0];
    const isDisplay = token.startsWith('$$') && token.endsWith('$$');
    const expr = isDisplay ? token.slice(2, -2).trim() : token.slice(1, -1).trim();

    const rendered = katex.renderToString(expr, {
      displayMode: isDisplay,
      throwOnError: false,
      strict: false,
      trust: false,
    });
    parts.push(rendered);
    lastIndex = tokenRegex.lastIndex;
  }

  if (lastIndex < text.length) {
    parts.push(formatPlain(text.slice(lastIndex)));
  }

  return parts.join('');
}

function splitMarkdownCells(line: string): string[] {
  const trimmed = line.trim();
  const cells: string[] = [];
  let current = '';
  for (let i = 0; i < trimmed.length; i++) {
    const ch = trimmed[i];
    if (ch === '\\' && i + 1 < trimmed.length && trimmed[i + 1] === '|') {
      current += '|';
      i++;
      continue;
    }
    if (ch === '|') {
      cells.push(current.trim());
      current = '';
    } else {
      current += ch;
    }
  }
  cells.push(current.trim());

  if (trimmed.startsWith('|') && cells.length > 0 && cells[0] === '') {
    cells.shift();
  }
  if (trimmed.endsWith('|') && cells.length > 0 && cells[cells.length - 1] === '') {
    cells.pop();
  }
  return cells;
}

function buildHtmlTable(headerLine: string, bodyLines: string[]): string {
  const headers = splitMarkdownCells(headerLine);
  const colCount = headers.length;
  const thHtml = headers
    .map(
      (h) =>
        `<th class="border border-border bg-muted/60 px-2.5 py-1.5 text-center font-semibold whitespace-nowrap">${renderInlineLatex(h, false)}</th>`
    )
    .join('');

  const bodyHtml = bodyLines
    .map((line) => {
      const cells = splitMarkdownCells(line);
      const tds = Array.from({ length: colCount }, (_, idx) => {
        const val = cells[idx] ?? '';
        return `<td class="border border-border px-2.5 py-1.5 text-center whitespace-nowrap">${renderInlineLatex(val, false)}</td>`;
      }).join('');
      return `<tr>${tds}</tr>`;
    })
    .join('');

  return (
    '<div class="my-2 overflow-x-auto rounded-md border border-border">' +
    '<table class="w-full border-collapse text-xs sm:text-sm">' +
    `<thead><tr>${thHtml}</tr></thead>` +
    (bodyHtml ? `<tbody>${bodyHtml}</tbody>` : '') +
    '</table></div>'
  );
}

function renderLatexToHtml(text: string): string {
  if (!text) return '';

  const lines = text.split(/\r?\n/);
  const blocks: string[] = [];
  let textBuf: string[] = [];

  const flushText = () => {
    if (textBuf.length === 0) return;
    blocks.push(renderInlineLatex(textBuf.join('\n'), true));
    textBuf = [];
  };

  let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    const next = i + 1 < lines.length ? lines[i + 1] : null;
    if (
      line.trim().includes('|') &&
      next !== null &&
      MD_SEPARATOR_RE.test(next.trim())
    ) {
      flushText();
      const bodyLines: string[] = [];
      let j = i + 2;
      while (j < lines.length && lines[j].trim().startsWith('|') && lines[j].trim().includes('|')) {
        bodyLines.push(lines[j]);
        j++;
      }
      blocks.push(buildHtmlTable(line, bodyLines));
      i = j;
      continue;
    }
    textBuf.push(line);
    i++;
  }
  flushText();

  return blocks.join('');
}

export function MathText({
  text,
  className,
}: {
  text?: string | null;
  className?: string;
}) {
  const html = React.useMemo(() => renderLatexToHtml(text ?? ''), [text]);

  return (
    <div
      className={cn('text-sm leading-relaxed break-words [&_.katex-display]:my-2', className)}
      dangerouslySetInnerHTML={{ __html: html }}
    />
  );
}
