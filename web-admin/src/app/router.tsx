import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { getPortalHome, useAuth } from '@/auth/AuthProvider';
import { ChangePasswordPage } from '@/auth/ChangePasswordPage';
import { ForgotPasswordPage } from '@/auth/ForgotPasswordPage';
import { LoginPage } from '@/auth/LoginPage';
import { RequireRole } from '@/auth/RequireRole';
import { AdminLayout } from '@/portals/admin/AdminLayout';
import { AssessmentsPage } from '@/portals/admin/pages/AssessmentsPage';
import { AttendancePage } from '@/portals/admin/pages/AttendancePage';
import { BroadcastsPage } from '@/portals/admin/pages/BroadcastsPage';
import { CourseDetailPage } from '@/portals/admin/pages/CourseDetailPage';
import { CoursesPage } from '@/portals/admin/pages/CoursesPage';
import { CurriculumPage } from '@/portals/admin/pages/CurriculumPage';
import { DashboardPage } from '@/portals/admin/pages/DashboardPage';
import { FinancePage } from '@/portals/admin/pages/FinancePage';
import { LeavePage } from '@/portals/admin/pages/LeavePage';
import { PayrollPage } from '@/portals/admin/pages/PayrollPage';
import { TimetablePage } from '@/portals/admin/pages/TimetablePage';
import { UsersManagementPage } from '@/portals/admin/pages/UsersManagementPage';
import { TeacherLayout } from '@/portals/teacher/TeacherLayout';
import { QuizBuilderPage } from '@/portals/teacher/pages/QuizBuilderPage';
import { TeacherCourseDetailPage } from '@/portals/teacher/pages/TeacherCourseDetailPage';
import { TeacherCoursesPage } from '@/portals/teacher/pages/TeacherCoursesPage';
import { TeacherGradingPage } from '@/portals/teacher/pages/TeacherGradingPage';
import { TeacherHomePage } from '@/portals/teacher/pages/TeacherHomePage';
import { TeacherLeavePage } from '@/portals/teacher/pages/TeacherLeavePage';
import { TeacherQuizBankPage } from '@/portals/teacher/pages/TeacherQuizBankPage';
import { TeacherQuizzesPage } from '@/portals/teacher/pages/TeacherQuizzesPage';
import { TeacherSchedulePayrollPage } from '@/portals/teacher/pages/TeacherSchedulePayrollPage';

function RootRedirect() {
  const { isAuthenticated, user, mustChangePassword } = useAuth();
  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }
  if (mustChangePassword) {
    return <Navigate to="/change-password?forced=1" replace />;
  }
  return <Navigate to={getPortalHome(user.role)} replace />;
}

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<RootRedirect />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/change-password" element={<ChangePasswordPage />} />

        {/* Cổng Quản trị (ADMIN) */}
        <Route element={<RequireRole allowed={['ADMIN']} />}>
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<DashboardPage />} />
            <Route path="students" element={<UsersManagementPage role="STUDENT" />} />
            <Route path="teachers" element={<UsersManagementPage role="TEACHER" />} />
            <Route path="courses" element={<CoursesPage />} />
            <Route path="courses/:id" element={<CourseDetailPage />} />
            <Route path="curriculum" element={<CurriculumPage />} />
            <Route path="timetable" element={<TimetablePage />} />
            <Route path="attendance" element={<AttendancePage />} />
            <Route path="leave" element={<LeavePage />} />
            <Route path="assessments" element={<AssessmentsPage />} />
            <Route path="finance" element={<FinancePage />} />
            <Route path="payroll" element={<PayrollPage />} />
            <Route path="broadcasts" element={<BroadcastsPage />} />
          </Route>
        </Route>

        {/* Cổng Giảng viên (TEACHER) */}
        <Route element={<RequireRole allowed={['TEACHER']} />}>
          <Route path="/teacher" element={<TeacherLayout />}>
            <Route index element={<TeacherHomePage />} />
            <Route path="courses" element={<TeacherCoursesPage />} />
            <Route path="courses/:id" element={<TeacherCourseDetailPage />} />
            <Route path="grading" element={<TeacherGradingPage />} />
            <Route path="quizzes" element={<TeacherQuizzesPage />} />
            <Route path="quizzes/:id/edit" element={<QuizBuilderPage />} />
            <Route path="quizzes/bank" element={<TeacherQuizBankPage />} />
            <Route path="leave" element={<TeacherLeavePage />} />
            <Route path="schedule" element={<TeacherSchedulePayrollPage />} />
          </Route>
        </Route>

        <Route path="*" element={<RootRedirect />} />
      </Routes>
    </BrowserRouter>
  );
}
