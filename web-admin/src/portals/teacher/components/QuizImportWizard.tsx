import * as React from 'react';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  FileCode2,
  FileSpreadsheet,
  FileText,
  ImagePlus,
  Loader2,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import type {
  BatchImagesUploadResponseDto,
  CourseDto,
  QuizImportResponseDto,
  QuizMode,
} from '@/api/types';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { TopicPicker } from '@/components/shared/TopicPicker';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { downloadBlob } from '@/lib/month';

interface QuizImportWizardProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courses: CourseDto[];
  defaultCourseId?: number | null;
  onImported?: () => void;
}

export function QuizImportWizard({
  open,
  onOpenChange,
  courses,
  defaultCourseId,
  onImported,
}: QuizImportWizardProps) {
  const navigate = useNavigate();

  const [step, setStep] = React.useState<1 | 2>(1);
  const [courseId, setCourseId] = React.useState('');
  const [title, setTitle] = React.useState('');
  const [mode, setMode] = React.useState<QuizMode>('EXAM');
  const [durationMinutes, setDurationMinutes] = React.useState('45');
  const [defaultTopicId, setDefaultTopicId] = React.useState<number | null>(null);
  const [defaultTopicPath, setDefaultTopicPath] = React.useState<string | null>(null);
  const [inheritPreviousTopic, setInheritPreviousTopic] = React.useState(true);
  const [excelFile, setExcelFile] = React.useState<File | null>(null);
  const [importing, setImporting] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  const [importRes, setImportRes] = React.useState<QuizImportResponseDto | null>(null);
  const [batchRes, setBatchRes] = React.useState<BatchImagesUploadResponseDto | null>(null);
  const [uploadingImages, setUploadingImages] = React.useState(false);
  const [downloadingFormat, setDownloadingFormat] = React.useState<'xlsx' | 'docx' | 'tex' | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setStep(1);
    const defaultValid =
      defaultCourseId && courses.some((c) => c.id === defaultCourseId)
        ? String(defaultCourseId)
        : courses[0]
          ? String(courses[0].id)
          : '';
    setCourseId(defaultValid);
    setTitle('');
    setMode('EXAM');
    setDurationMinutes('45');
    setDefaultTopicId(null);
    setDefaultTopicPath(null);
    setInheritPreviousTopic(true);
    setExcelFile(null);
    setError(null);
    setImportRes(null);
    setBatchRes(null);
  }, [open, defaultCourseId, courses]);

  React.useEffect(() => {
    if (!open) return;
    if (courses.length === 0) {
      if (courseId) setCourseId('');
      return;
    }
    if (courseId && !courses.some((c) => String(c.id) === courseId)) {
      setCourseId(String(courses[0].id));
    }
  }, [open, courses, courseId]);

  const handleDownloadTemplate = async (format: 'xlsx' | 'docx' | 'tex') => {
    setDownloadingFormat(format);
    try {
      const blob = await assessmentsApi.quizTemplate(format);
      downloadBlob(blob, `quiz_template.${format}`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không tải được file mẫu');
    } finally {
      setDownloadingFormat(null);
    }
  };

  const handleImportExcel = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!courseId || !excelFile) {
      setError('Vui lòng chọn lớp học và tệp đề (.xlsx, .tex, .docx)');
      return;
    }
    if (mode === 'EXAM' && (!durationMinutes.trim() || Number(durationMinutes) < 1)) {
      setError('Đề kiểm tra bắt buộc đặt thời lượng làm bài (>= 1 phút)');
      return;
    }
    const quizTitle =
      title.trim() || excelFile.name.replace(/\.(xlsx|tex|docx)$/i, '');
    setImporting(true);
    setError(null);
    try {
      const fd = new FormData();
      fd.append('title', quizTitle);
      fd.append('mode', mode);
      if (durationMinutes.trim()) {
        fd.append('durationMinutes', String(Number(durationMinutes)));
      }
      if (defaultTopicId != null) {
        fd.append('defaultTopicId', String(defaultTopicId));
      }
      fd.append('inheritPreviousTopic', String(inheritPreviousTopic));
      fd.append('file', excelFile);
      const res = await assessmentsApi.importQuiz(Number(courseId), fd);
      setImportRes(res.data);
      setStep(2);
      toast.success(`Đã nhập ${res.data.quiz.questionCount} câu hỏi (bản nháp)`);
      onImported?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể import tệp đề');
    } finally {
      setImporting(false);
    }
  };

  const handleUploadBatch = async (files: File[]) => {
    if (!importRes || files.length === 0) return;
    setUploadingImages(true);
    setError(null);
    try {
      const fd = new FormData();
      const zipFile = files.find((f) => f.name.toLowerCase().endsWith('.zip'));
      if (zipFile) {
        fd.append('zip', zipFile);
      } else {
        for (const f of files) {
          fd.append('files', f);
        }
      }
      const res = await assessmentsApi.uploadQuizImages(importRes.quiz.id, fd);
      setBatchRes(res.data);
      toast.success(`Đã khớp ${res.data.matched} ảnh vào câu hỏi`);
      onImported?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tải ảnh đính kèm');
    } finally {
      setUploadingImages(false);
    }
  };

  const selectedCourse = React.useMemo(
    () => courses.find((c) => String(c.id) === courseId) ?? null,
    [courses, courseId]
  );

  const currentMissing = batchRes
    ? batchRes.stillMissing
    : importRes?.missingImages ?? [];

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl max-h-[88vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>
            {step === 1
              ? 'Import đề Quiz (.xlsx · .tex · .docx)'
              : 'Bước 2: Upload ảnh đính kèm (nếu có)'}
          </DialogTitle>
          <DialogDescription>
            {step === 1
              ? 'Hỗ trợ mẫu Excel 14 cột (.xlsx), LaTeX ex_test (.tex) và Word (.docx) cho 3 dạng câu hỏi THPT.'
              : 'Kéo thả nhiều ảnh hoặc 1 file .zip chứa ảnh để hệ thống tự khớp theo tên tệp.'}
          </DialogDescription>
        </DialogHeader>

        {error && (
          <div
            role="alert"
            className="mt-3 flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        {step === 1 ? (
          <form onSubmit={handleImportExcel} className="mt-4 space-y-4">
            <div className="space-y-2.5 rounded-md border border-border bg-muted/40 p-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-medium text-foreground">
                  Tải file mẫu chuẩn THPT (3 dạng câu hỏi)
                </span>
                <span className="text-muted-foreground">Excel · Word · LaTeX</span>
              </div>
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="justify-start bg-card"
                  disabled={downloadingFormat !== null}
                  onClick={() => void handleDownloadTemplate('xlsx')}
                >
                  {downloadingFormat === 'xlsx' ? (
                    <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                  ) : (
                    <FileSpreadsheet className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                  )}
                  Mẫu Excel (.xlsx)
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="justify-start bg-card"
                  disabled={downloadingFormat !== null}
                  onClick={() => void handleDownloadTemplate('docx')}
                >
                  {downloadingFormat === 'docx' ? (
                    <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                  ) : (
                    <FileText className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                  )}
                  Mẫu Word (.docx)
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="justify-start bg-card"
                  disabled={downloadingFormat !== null}
                  onClick={() => void handleDownloadTemplate('tex')}
                >
                  {downloadingFormat === 'tex' ? (
                    <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                  ) : (
                    <FileCode2 className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                  )}
                  Mẫu LaTeX (.tex)
                </Button>
              </div>
              <p className="leading-relaxed text-muted-foreground">
                <strong className="font-medium text-foreground">Excel:</strong> 14 cột chuẩn.{' '}
                <strong className="font-medium text-foreground">Word:</strong> chia{' '}
                <code>PHẦN I/II/III</code>, mỗi câu <code>Câu 1: ...</code>, đáp án đúng tô đỏ/gạch
                chân hoặc ghi <code>Đáp án: ...</code>.{' '}
                <strong className="font-medium text-foreground">LaTeX:</strong> khối{' '}
                <code>\begin{'{ex}'}...\end{'{ex}'}</code> với <code>\choice</code>,{' '}
                <code>\choiceTF</code>, <code>\shortans</code>, <code>\True</code>.
              </p>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label>Lớp áp dụng *</Label>
                <Select
                  value={courseId}
                  onValueChange={(val) => {
                    setCourseId(val);
                    setDefaultTopicId(null);
                    setDefaultTopicPath(null);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="-- Chọn lớp học --" />
                  </SelectTrigger>
                  <SelectContent>
                    {courses.map((c) => (
                      <SelectItem key={c.id} value={String(c.id)}>
                        {c.courseName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label>Chế độ Quiz</Label>
                <Select value={mode} onValueChange={(v) => setMode(v as QuizMode)}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="EXAM">Kiểm tra (1 lượt · tính điểm)</SelectItem>
                    <SelectItem value="PRACTICE">Ôn tập (làm lại · kiểm tra câu)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="imp-title">Tên đề Quiz</Label>
                <Input
                  id="imp-title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Để trống sẽ lấy theo tên tệp đề"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="imp-dur">
                  {mode === 'PRACTICE' ? 'Thời lượng (phút · tùy chọn)' : 'Thời lượng (phút) *'}
                </Label>
                <Input
                  id="imp-dur"
                  type="number"
                  min={1}
                  max={600}
                  placeholder={mode === 'PRACTICE' ? 'Không giới hạn' : '45'}
                  value={durationMinutes}
                  onChange={(e) => setDurationMinutes(e.target.value)}
                  required={mode === 'EXAM'}
                />
              </div>
            </div>

            <div className="rounded-md border border-border bg-muted/20 p-3 space-y-2.5">
              <div className="space-y-1.5">
                <Label>Chủ đề / Bài mặc định cho cả file (tùy chọn · C0)</Label>
                <TopicPicker
                  curriculumRootId={selectedCourse?.curriculumRootId ?? null}
                  value={defaultTopicId}
                  selectedLabel={defaultTopicPath}
                  onChange={(id, path) => {
                    setDefaultTopicId(id);
                    setDefaultTopicPath(path ?? null);
                  }}
                  allowPropose
                  placeholder="Áp dụng cho các câu chưa ghi chủ đề trong file..."
                />
              </div>
              <label className="flex items-center gap-2 text-xs text-foreground cursor-pointer select-none">
                <input
                  type="checkbox"
                  className="h-4 w-4 rounded border-input accent-primary"
                  checked={inheritPreviousTopic}
                  onChange={(e) => setInheritPreviousTopic(e.target.checked)}
                />
                <span>Tự kế thừa chủ đề từ câu liền trước khi cột/tag chủ đề bỏ trống</span>
              </label>
            </div>

            <FileDropzone
              accept=".xlsx,.tex,.docx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.openxmlformats-officedocument.wordprocessingml.document,text/x-tex"
              maxSizeMB={15}
              onFiles={(files) => setExcelFile(files[0] ?? null)}
              title={excelFile ? excelFile.name : 'Chọn hoặc kéo thả tệp .xlsx, .tex hoặc .docx'}
              hint="Hỗ trợ Excel 14 cột (.xlsx), LaTeX ex_test (.tex), Word (.docx) · Tối đa 15 MB"
            />

            {excelFile && (
              <div className="flex items-center gap-2 text-xs text-foreground">
                <FileSpreadsheet className="h-4 w-4 text-primary" aria-hidden="true" />
                <span className="truncate font-medium">{excelFile.name}</span>
              </div>
            )}

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={importing || !excelFile || !courseId}>
                {importing && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Tải lên &amp; Phân tích đề
              </Button>
            </DialogFooter>
          </form>
        ) : importRes ? (
          <div className="mt-4 space-y-4">
            <div className="flex items-start gap-2.5 rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3.5 text-sm text-[#067647]">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <div>
                <div className="font-semibold">
                  Đã tạo đề nháp “{importRes.quiz.title}” ({importRes.quiz.questionCount} câu hỏi)
                </div>
                {batchRes && (
                  <div className="text-xs mt-0.5">
                    Đã khớp thêm <strong className="tabular-nums">{batchRes.matched}</strong> ảnh.
                  </div>
                )}
              </div>
            </div>

            {importRes.warnings.length > 0 && (
              <div className="rounded-md border border-[#FEDF89] bg-[#FFFAEB] p-3 text-xs text-[#B54708] space-y-1">
                <div className="font-semibold flex items-center gap-1.5">
                  <AlertTriangle className="h-4 w-4" aria-hidden="true" />
                  Cảnh báo khi đọc file ({importRes.warnings.length})
                </div>
                <ul className="list-disc pl-5 space-y-0.5 max-h-28 overflow-y-auto">
                  {importRes.warnings.map((w, i) => (
                    <li key={i}>{w}</li>
                  ))}
                </ul>
              </div>
            )}

            {currentMissing.length > 0 ? (
              <div className="rounded-md border border-[#FECDCA] bg-[#FEF3F2] p-3 text-xs text-[#B42318] space-y-1.5">
                <div className="font-semibold">
                  Còn thiếu {currentMissing.length} ảnh tham chiếu (chưa thể Xuất bản nếu chưa upload):
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {currentMissing.map((name) => (
                    <code
                      key={name}
                      className="rounded bg-white px-2 py-0.5 font-mono text-[11px] border border-[#FECDCA]"
                    >
                      {name}
                    </code>
                  ))}
                </div>
              </div>
            ) : (
              <div className="rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3 text-xs text-[#067647]">
                Tất cả ảnh tham chiếu đã đầy đủ! Thầy/cô có thể vào trình soạn thảo để kiểm tra công thức KaTeX và xuất bản.
              </div>
            )}

            {batchRes && batchRes.unmatchedUploaded.length > 0 && (
              <div className="rounded-md border border-[#FEDF89] bg-[#FFFAEB] p-3 text-xs text-[#B54708]">
                Ảnh tải lên nhưng không khớp tên trong đề: {batchRes.unmatchedUploaded.join(', ')}
              </div>
            )}

            <div className="space-y-2">
              <Label className="flex items-center gap-1.5">
                <ImagePlus className="h-4 w-4 text-primary" aria-hidden="true" />
                Upload nhiều ảnh hoặc 1 file .zip chứa ảnh
              </Label>
              <div className="rounded-md border border-border bg-muted/20 p-3 space-y-2.5">
              <div className="space-y-1.5">
                <Label>Chủ đề / Bài mặc định cho cả file (tùy chọn · C0)</Label>
                <TopicPicker
                  curriculumRootId={selectedCourse?.curriculumRootId ?? null}
                  value={defaultTopicId}
                  selectedLabel={defaultTopicPath}
                  onChange={(id, path) => {
                    setDefaultTopicId(id);
                    setDefaultTopicPath(path ?? null);
                  }}
                  allowPropose
                  placeholder="Áp dụng cho các câu chưa ghi chủ đề trong file..."
                />
              </div>
              <label className="flex items-center gap-2 text-xs text-foreground cursor-pointer select-none">
                <input
                  type="checkbox"
                  className="h-4 w-4 rounded border-input accent-primary"
                  checked={inheritPreviousTopic}
                  onChange={(e) => setInheritPreviousTopic(e.target.checked)}
                />
                <span>Tự kế thừa chủ đề từ câu liền trước khi cột/tag chủ đề bỏ trống</span>
              </label>
            </div>

            <FileDropzone
                accept=".zip,image/png,image/jpeg,image/webp"
                multiple
                maxSizeMB={25}
                disabled={uploadingImages}
                onFiles={(files) => void handleUploadBatch(files)}
                title={
                  uploadingImages
                    ? 'Đang tải và đối khớp ảnh...'
                    : 'Kéo thả nhiều ảnh hoặc 1 tệp .zip'
                }
                hint="Tự động khớp tên tệp không phân biệt hoa thường (tối đa 25 MB)"
              />
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Để sau
              </Button>
              <Button
                type="button"
                onClick={() => {
                  onOpenChange(false);
                  navigate(`/teacher/quizzes/${importRes.quiz.id}/edit`, {
                    state: { importWarnings: importRes.warnings },
                  });
                }}
              >
                Tiếp tục vào trình soạn thảo
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Button>
            </DialogFooter>
          </div>
        ) : null}
      </DialogContent>
    </Dialog>
  );
}
