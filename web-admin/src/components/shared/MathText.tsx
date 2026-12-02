import * as React from 'react';
import katex from 'katex';
import 'katex/dist/katex.min.css';
import { cn } from '@/lib/cn';

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function renderLatexToHtml(text: string): string {
  if (!text) return '';

  // Tách block $$...$$ và inline $...$ trước, escape HTML phần văn bản thường
  const tokenRegex = /(\$\$[\s\S]+?\$\$|\$(?:\\.|[^$\n])+?\$)/g;
  const parts: string[] = [];
  let lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = tokenRegex.exec(text)) !== null) {
    if (match.index > lastIndex) {
      parts.push(escapeHtml(text.slice(lastIndex, match.index)).replace(/\n/g, '<br />'));
    }
    const token = match[0];
    const isDisplay = token.startsWith('$$') && token.endsWith('$$');
    const expr = isDisplay ? token.slice(2, -2).trim() : token.slice(1, -1).trim();

    // Làm sạch đầu vào tối thiểu trước khi truyền vào KaTeX (trust=false mặc định)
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
    parts.push(escapeHtml(text.slice(lastIndex)).replace(/\n/g, '<br />'));
  }

  return parts.join('');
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
