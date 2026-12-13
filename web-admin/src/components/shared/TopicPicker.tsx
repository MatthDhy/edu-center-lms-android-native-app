import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, ChevronDown, Loader2, Plus, Search, X } from 'lucide-react';
import { toast } from 'sonner';
import { topicsApi } from '@/api/endpoints/topics';
import { queryKeys } from '@/api/query-keys';
import type { TopicNodeDto } from '@/api/types';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { cn } from '@/lib/cn';

interface TopicPickerProps {
  curriculumRootId?: number | null;
  value: number | null | undefined;
  selectedLabel?: string | null;
  onChange: (topicId: number | null, topicPath?: string | null) => void;
  allowPropose?: boolean;
  disabled?: boolean;
  placeholder?: string;
  className?: string;
}

interface FlatOption {
  id: number;
  name: string;
  path: string;
  isChapter: boolean;
  pending: boolean;
}

function flattenChapters(
  chapters: TopicNodeDto[],
  prefix = ''
): { chapter: TopicNodeDto; pathPrefix: string; items: FlatOption[] }[] {
  return chapters.map((ch) => {
    const chPath = prefix ? `${prefix} › ${ch.name}` : ch.name;
    const items: FlatOption[] = [
      {
        id: ch.id,
        name: ch.name,
        path: chPath,
        isChapter: true,
        pending: ch.status === 'PENDING',
      },
      ...ch.children.map((ls) => ({
        id: ls.id,
        name: ls.name,
        path: `${chPath} › ${ls.name}`,
        isChapter: false,
        pending: ls.status === 'PENDING',
      })),
    ];
    return { chapter: ch, pathPrefix: chPath, items };
  });
}

export function TopicPicker({
  curriculumRootId,
  value,
  selectedLabel,
  onChange,
  allowPropose = false,
  disabled = false,
  placeholder = 'Chọn Chương / Bài học...',
  className,
}: TopicPickerProps) {
  const qc = useQueryClient();
  const [open, setOpen] = React.useState(false);
  const [search, setSearch] = React.useState('');
  const [proposingChapterId, setProposingChapterId] = React.useState<number | null>(null);
  const [proposeName, setProposeName] = React.useState('');
  const [proposing, setProposing] = React.useState(false);

  const treeQuery = useQuery({
    queryKey: queryKeys.topicTree(curriculumRootId ?? null, true),
    queryFn: () => topicsApi.tree(curriculumRootId ?? null, true).then((r) => r.data),
    enabled: open || value != null,
  });

  const groups = React.useMemo(() => {
    const raw = treeQuery.data ?? [];
    if (curriculumRootId != null) {
      return flattenChapters(raw);
    }
    const result: ReturnType<typeof flattenChapters> = [];
    for (const subj of raw) {
      for (const grade of subj.children) {
        result.push(...flattenChapters(grade.children, `${subj.name} · ${grade.name}`));
      }
    }
    return result;
  }, [treeQuery.data, curriculumRootId]);

  const allOptions = React.useMemo(
    () => groups.flatMap((g) => g.items),
    [groups]
  );

  const currentOption = React.useMemo(
    () => allOptions.find((o) => o.id === value) ?? null,
    [allOptions, value]
  );

  const displayText = currentOption?.path ?? selectedLabel ?? '';

  const filteredGroups = React.useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return groups;
    return groups
      .map((g) => ({
        ...g,
        items: g.items.filter(
          (i) =>
            i.name.toLowerCase().includes(q) || i.path.toLowerCase().includes(q)
        ),
      }))
      .filter((g) => g.items.length > 0);
  }, [groups, search]);

  const handlePropose = async (chapterId: number, chapterName: string) => {
    const trimmed = proposeName.trim();
    if (!trimmed) {
      toast.error('Nhập tên bài học mới');
      return;
    }
    setProposing(true);
    try {
      const res = await topicsApi.proposeLesson({ parentId: chapterId, name: trimmed });
      toast.success('Đã gửi đề xuất bài mới (Chờ duyệt)');
      void qc.invalidateQueries({ queryKey: ['topics'] });
      void qc.invalidateQueries({ queryKey: ['courses'] });
      onChange(res.data.id, `${chapterName} › ${res.data.name}`);
      setProposingChapterId(null);
      setProposeName('');
      setOpen(false);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể đề xuất bài học');
    } finally {
      setProposing(false);
    }
  };

  return (
    <Popover open={open} onOpenChange={setOpen} className="block w-full min-w-0">
      <PopoverTrigger
        disabled={disabled}
        title={displayText || undefined}
        className={cn(
          'flex h-9 w-full min-w-0 max-w-full overflow-hidden items-center justify-between gap-2 rounded-md border border-input bg-card px-3 text-left text-sm transition-colors hover:bg-accent/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50 cursor-pointer',
          className
        )}
      >
        <span className={cn('min-w-0 flex-1 truncate', !displayText && 'text-muted-foreground')}>
          {displayText || placeholder}
        </span>
        <span className="flex items-center gap-1 shrink-0">
          {value != null && !disabled && (
            <span
              role="button"
              tabIndex={-1}
              aria-label="Bỏ chọn bài học"
              onClick={(e) => {
                e.stopPropagation();
                onChange(null, null);
              }}
              className="rounded p-0.5 text-muted-foreground hover:bg-muted hover:text-foreground"
            >
              <X className="h-3.5 w-3.5" aria-hidden="true" />
            </span>
          )}
          <ChevronDown className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
        </span>
      </PopoverTrigger>

      <PopoverContent align="start" className="w-[340px] sm:w-[400px] p-2">
        <div className="relative mb-2">
          <Search
            className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-muted-foreground"
            aria-hidden="true"
          />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Tìm theo tên chương hoặc bài..."
            className="h-8 pl-8 text-xs"
          />
        </div>

        <div className="max-h-72 overflow-y-auto space-y-2 pr-1">
          {treeQuery.isLoading ? (
            <div className="py-6 text-center text-xs text-muted-foreground">
              Đang tải khung chương trình...
            </div>
          ) : filteredGroups.length === 0 ? (
            <div className="py-6 text-center text-xs text-muted-foreground">
              {curriculumRootId == null
                ? 'Chưa có khung chương trình nào.'
                : 'Không tìm thấy bài học phù hợp.'}
            </div>
          ) : (
            filteredGroups.map((g) => (
              <div key={g.chapter.id} className="space-y-0.5">
                {g.items.map((item) => {
                  const selected = item.id === value;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => {
                        onChange(item.id, item.path);
                        setOpen(false);
                      }}
                      className={cn(
                        'flex w-full items-center justify-between gap-2 rounded px-2 py-1.5 text-left text-xs transition-colors hover:bg-accent cursor-pointer',
                        item.isChapter ? 'font-semibold text-foreground bg-muted/40' : 'pl-5 text-foreground',
                        selected && 'bg-primary text-primary-foreground hover:bg-primary'
                      )}
                    >
                      <span className="truncate">{item.name}</span>
                      <span className="flex items-center gap-1 shrink-0">
                        {item.pending && (
                          <StatusBadge
                            status="PENDING"
                            label="Chờ duyệt"
                            className="h-4 px-1.5 text-[10px]"
                          />
                        )}
                        {selected && <Check className="h-3.5 w-3.5" aria-hidden="true" />}
                      </span>
                    </button>
                  );
                })}

                {allowPropose && (
                  <div className="pl-5 pt-0.5">
                    {proposingChapterId === g.chapter.id ? (
                      <div className="flex items-center gap-1.5 py-1">
                        <Input
                          value={proposeName}
                          onChange={(e) => setProposeName(e.target.value)}
                          placeholder="Tên bài mới..."
                          className="h-7 text-xs"
                          onKeyDown={(e) => {
                            if (e.key === 'Enter') {
                              e.preventDefault();
                              void handlePropose(g.chapter.id, g.pathPrefix);
                            }
                          }}
                        />
                        <Button
                          type="button"
                          size="sm"
                          className="h-7 px-2 text-xs"
                          disabled={proposing}
                          onClick={() => void handlePropose(g.chapter.id, g.pathPrefix)}
                        >
                          {proposing ? (
                            <Loader2 className="h-3 w-3 animate-spin" aria-hidden="true" />
                          ) : (
                            'Gửi'
                          )}
                        </Button>
                        <Button
                          type="button"
                          size="sm"
                          variant="ghost"
                          className="h-7 px-1.5 text-xs"
                          onClick={() => {
                            setProposingChapterId(null);
                            setProposeName('');
                          }}
                        >
                          Hủy
                        </Button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setProposingChapterId(g.chapter.id);
                          setProposeName('');
                        }}
                        className="inline-flex items-center gap-1 py-1 text-[11px] font-medium text-primary hover:underline cursor-pointer"
                      >
                        <Plus className="h-3 w-3" aria-hidden="true" />
                        Đề xuất bài mới
                      </button>
                    )}
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      </PopoverContent>
    </Popover>
  );
}
