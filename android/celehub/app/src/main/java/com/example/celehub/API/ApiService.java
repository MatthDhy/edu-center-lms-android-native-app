package com.example.celehub.API;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

import com.example.celehub.Model.AnswerRequest;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.AttendanceLiveResponse;
import com.example.celehub.Model.AttendanceMatrixResponse;
import com.example.celehub.Model.AttendanceSessionItem;
import com.example.celehub.Model.AuthResponse;
import com.example.celehub.Model.BankAccountDto;
import com.example.celehub.Model.BatchImagesUploadResponse;
import com.example.celehub.Model.ChangePasswordRequest;
import com.example.celehub.Model.CheckInRequest;
import com.example.celehub.Model.CheckInResult;
import com.example.celehub.Model.CheckQuestionRequest;
import com.example.celehub.Model.ClassGradesResponse;
import com.example.celehub.Model.CloneQuizRequest;
import com.example.celehub.Model.CourseGradesItem;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.CourseMaterialTreeDto;
import com.example.celehub.Model.CreateLeaveRequest;
import com.example.celehub.Model.CreateQuizRequest;
import com.example.celehub.Model.CreateSessionRequest;
import com.example.celehub.Model.CurriculumSummaryDto;
import com.example.celehub.Model.ExtendSessionRequest;
import com.example.celehub.Model.ForceChangePasswordRequest;
import com.example.celehub.Model.ForgotPasswordRequest;
import com.example.celehub.Model.GradeBody;
import com.example.celehub.Model.HomeStudentResponse;
import com.example.celehub.Model.HomeTeacherResponse;
import com.example.celehub.Model.KnowledgeResolveDto;
import com.example.celehub.Model.LeaveRequestItem;
import com.example.celehub.Model.LeaveReviewRequest;
import com.example.celehub.Model.LeaveSuggestionItem;
import com.example.celehub.Model.LessonItem;
import com.example.celehub.Model.LoginRequest;
import com.example.celehub.Model.MaterialItem;
import com.example.celehub.Model.MyAttendanceRecord;
import com.example.celehub.Model.MyPayrollResponse;
import com.example.celehub.Model.NotificationPage;
import com.example.celehub.Model.PayrollMonthSummary;
import com.example.celehub.Model.ProfileResponse;
import com.example.celehub.Model.ProposeTopicRequest;
import com.example.celehub.Model.QuestionCheckDto;
import com.example.celehub.Model.QuizAttemptSummaryDto;
import com.example.celehub.Model.QuizBankItemDto;
import com.example.celehub.Model.QuizDetailDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizImportResponse;
import com.example.celehub.Model.TopicNodeDto;
import com.example.celehub.Model.UpdateCourseCurriculumRequest;
import com.example.celehub.Model.UpdateMaterialRequest;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizResultsDto;
import com.example.celehub.Model.QuizReviewDto;
import com.example.celehub.Model.QuizSessionDto;
import com.example.celehub.Model.ReceiptResponse;
import com.example.celehub.Model.RegisterDeviceRequest;
import com.example.celehub.Model.ReplaceQuestionsRequest;
import com.example.celehub.Model.ResetPasswordRequest;
import com.example.celehub.Model.SaveToBankRequest;
import com.example.celehub.Model.StudentItem;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.Model.SubmissionsOverview;
import com.example.celehub.Model.TeacherTaskItem;
import com.example.celehub.Model.TuitionBillItem;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.Model.UpdateAssignmentBody;
import com.example.celehub.Model.UpdateProfileRequest;
import com.example.celehub.Model.UpdateQuizDeadlineRequest;
import com.example.celehub.Model.UpdateQuizRequest;
import com.example.celehub.Model.UpdateRecordRequest;
import com.example.celehub.Model.UploadedImageDto;
import com.example.celehub.Model.UserDto;
import com.example.celehub.Model.VerifyOtpRequest;
import com.example.celehub.Model.VerifyOtpResponse;
import com.example.celehub.Model.VietQrResponse;

import java.util.List;
import java.util.Map;

/** Danh sách các API của backend mà app gọi. Mỗi hàm = một endpoint. */
public interface ApiService {

    // === AUTH & PROFILE ===

    @POST("api/auth/login")
    Call<ApiResponse<AuthResponse>> login(@Body LoginRequest request);

    @POST("api/auth/force-change-password")
    Call<ApiResponse<Void>> forceChangePassword(@Body ForceChangePasswordRequest request);

    @POST("api/auth/change-password")
    Call<ApiResponse<Void>> changePassword(@Body ChangePasswordRequest request);

    @POST("api/auth/logout")
    Call<ApiResponse<Void>> logout();

    @POST("api/auth/forgot-password/request")
    Call<ApiResponse<Void>> forgotRequest(@Body ForgotPasswordRequest request);

    @POST("api/auth/forgot-password/verify")
    Call<ApiResponse<VerifyOtpResponse>> forgotVerify(@Body VerifyOtpRequest request);

    @POST("api/auth/forgot-password/reset")
    Call<ApiResponse<Void>> forgotReset(@Body ResetPasswordRequest request);

    @GET("api/users/me")
    Call<ApiResponse<UserDto>> getMe();

    @GET("api/users/me/profile")
    Call<ApiResponse<ProfileResponse>> getMyProfile();

    @PATCH("api/users/me")
    Call<ApiResponse<UserDto>> updateProfile(@Body UpdateProfileRequest request);

    @Multipart
    @POST("api/users/me/avatar")
    Call<ApiResponse<UserDto>> uploadAvatar(@Part MultipartBody.Part file);

    @DELETE("api/users/me/avatar")
    Call<ApiResponse<UserDto>> deleteAvatar();

    // === HOME & SCHEDULE ===

    @GET("api/home/student")
    Call<ApiResponse<HomeStudentResponse>> getHomeStudent();

    @GET("api/home/teacher")
    Call<ApiResponse<HomeTeacherResponse>> getHomeTeacher();

    /** Lịch cá nhân của học viên hoặc giảng viên, tối đa 62 ngày một lần. from/to dạng yyyy-MM-dd. */
    @GET("api/lessons")
    Call<ApiResponse<List<LessonItem>>> getLessons(@Query("from") String from, @Query("to") String to);

    // === COURSE & MATERIAL ===

    /** Học viên: lớp đang học. Giảng viên: lớp đang phụ trách. */
    @GET("api/courses/mine")
    Call<ApiResponse<List<CourseItem>>> getMyCourses();

    @GET("api/courses/{id}")
    Call<ApiResponse<CourseItem>> getCourse(@Path("id") long id);

    @GET("api/courses/{id}/materials")
    Call<ApiResponse<List<MaterialItem>>> getMaterials(@Path("id") long courseId);

    /** Chỉ giảng viên (và admin). */
    @GET("api/courses/{id}/students")
    Call<ApiResponse<List<StudentItem>>> getCourseStudents(@Path("id") long courseId);

    /** Giảng viên đăng tài liệu cho lớp. title và file bắt buộc, description tùy chọn. */
    @Multipart
    @POST("api/courses/{courseId}/materials")
    Call<ApiResponse<MaterialItem>> uploadMaterial(@Path("courseId") long courseId,
                                                   @Part("title") RequestBody title,
                                                   @Part("description") RequestBody description,
                                                   @Part MultipartBody.Part file);

    /** Giảng viên đăng tài liệu có gắn Bài (topicId) và ghi chú trang (pageHint). */
    @Multipart
    @POST("api/courses/{courseId}/materials")
    Call<ApiResponse<MaterialItem>> uploadMaterial(@Path("courseId") long courseId,
                                                   @Part("title") RequestBody title,
                                                   @Part("description") RequestBody description,
                                                   @Part("topicId") RequestBody topicId,
                                                   @Part("pageHint") RequestBody pageHint,
                                                   @Part MultipartBody.Part file);

    /** Cây tài liệu Chương -> Bài của lớp. */
    @GET("api/courses/{courseId}/materials/tree")
    Call<ApiResponse<CourseMaterialTreeDto>> getMaterialTree(@Path("courseId") long courseId,
                                                             @Query("hideEmpty") Boolean hideEmpty);

    /** Cập nhật tài liệu (tiêu đề, mô tả, topicId, pageHint). */
    @PATCH("api/materials/{id}")
    Call<ApiResponse<MaterialItem>> updateMaterial(@Path("id") long materialId,
                                                   @Body UpdateMaterialRequest body);

    /** Giảng viên xóa tài liệu của lớp mình (xóa cả tệp, không khôi phục được). */
    @DELETE("api/materials/{id}")
    Call<ApiResponse<Void>> deleteMaterial(@Path("id") long materialId);

    // === TOPICS & KNOWLEDGE ===

    @GET("api/topics/curricula")
    Call<ApiResponse<java.util.List<CurriculumSummaryDto>>> getCurricula();

    @GET("api/topics/tree")
    Call<ApiResponse<java.util.List<TopicNodeDto>>> getTopicTree(@Query("rootId") Long rootId,
                                                                 @Query("includePending") Boolean includePending);

    @POST("api/topics/propose")
    Call<ApiResponse<TopicNodeDto>> proposeTopic(@Body ProposeTopicRequest body);

    @PATCH("api/courses/{id}/curriculum")
    Call<ApiResponse<CourseItem>> updateCourseCurriculum(@Path("id") long courseId,
                                                         @Body UpdateCourseCurriculumRequest body);

    @GET("api/knowledge/resolve")
    Call<ApiResponse<KnowledgeResolveDto>> resolveKnowledge(@Query("questionId") long questionId,
                                                            @Query("courseId") Long courseId);

    // === ASSIGNMENT ===

    /** Học viên: bài tập của mọi lớp đang học, kèm trạng thái. */
    @GET("api/assignments/mine")
    Call<ApiResponse<List<AssignmentItem>>> getMyAssignments();

    @GET("api/assignments/mine")
    Call<ApiResponse<List<AssignmentItem>>> getMyAssignments(@Query("courseId") Long courseId,
                                                            @Query("status") String status,
                                                            @Query("type") String type);

    @GET("api/assignments/mine")
    Call<ApiResponse<List<AssignmentItem>>> getMyAssignments(@Query("courseId") Long courseId,
                                                            @Query("status") String status,
                                                            @Query("type") String type,
                                                            @Query("sort") String sort);

    @GET("api/assignments/{id}")
    Call<ApiResponse<AssignmentItem>> getAssignment(@Path("id") long id);

    /** Nộp lần đầu hoặc nộp lại (khi chưa được chấm). Chỉ nhận một phần "file". */
    @Multipart
    @POST("api/assignments/{id}/submit")
    Call<ApiResponse<SubmissionItem>> submitAssignment(@Path("id") long id,
                                                       @Part MultipartBody.Part file);

    @DELETE("api/assignments/{id}/submission")
    Call<ApiResponse<Void>> deleteMySubmission(@Path("id") long assignmentId);

    /** Giảng viên: bài tập của một lớp. */
    @GET("api/teacher/tasks")
    Call<ApiResponse<List<TeacherTaskItem>>> getTeacherTasks(@Query("courseId") Long courseId);

    @GET("api/teacher/tasks")
    Call<ApiResponse<List<TeacherTaskItem>>> getTeacherTasks(@Query("courseId") Long courseId,
                                                             @Query("sort") String sort);

    /** Bài tập của một lớp. Giảng viên nhận thêm số bài đã nộp và đã chấm. */
    @GET("api/courses/{courseId}/assignments")
    Call<ApiResponse<List<AssignmentItem>>> getCourseAssignments(@Path("courseId") long courseId);

    @GET("api/courses/{courseId}/assignments")
    Call<ApiResponse<List<AssignmentItem>>> getCourseAssignments(@Path("courseId") long courseId,
                                                               @Query("sort") String sort);

    /** Giao bài tập mới. Chỉ title và deadline bắt buộc; description và file có thể là null. */
    @Multipart
    @POST("api/courses/{courseId}/assignments")
    Call<ApiResponse<AssignmentItem>> createAssignment(@Path("courseId") long courseId,
                                                       @Part("title") RequestBody title,
                                                       @Part("description") RequestBody description,
                                                       @Part("deadline") RequestBody deadline,
                                                       @Part MultipartBody.Part file);

    @Multipart
    @POST("api/courses/{courseId}/assignments")
    Call<ApiResponse<AssignmentItem>> createAssignment(@Path("courseId") long courseId,
                                                       @Part("title") RequestBody title,
                                                       @Part("description") RequestBody description,
                                                       @Part("deadline") RequestBody deadline,
                                                       @Part("maxScore") RequestBody maxScore,
                                                       @Part("graded") RequestBody graded,
                                                       @Part("allowLate") RequestBody allowLate,
                                                       @Part MultipartBody.Part file);

    /** Giảng viên: bài nộp của một bài tập (kèm thông tin bài). */
    @GET("api/assignments/{id}/submissions")
    Call<ApiResponse<SubmissionsOverview>> getSubmissions(@Path("id") long assignmentId);

    /** Chấm điểm. Backend từ chối điểm âm hoặc vượt điểm tối đa, và gửi thông báo cho học viên. */
    @PATCH("api/submissions/{id}/grade")
    Call<ApiResponse<SubmissionItem>> gradeSubmission(@Path("id") long submissionId,
                                                      @Body GradeBody body);

    /** Giảng viên sửa bài tập. Đổi hạn nộp thì backend tự gửi thông báo cho học viên. */
    @PUT("api/assignments/{id}")
    Call<ApiResponse<AssignmentItem>> updateAssignment(@Path("id") long id, @Body UpdateAssignmentBody body);

    /** Giảng viên xóa bài tập, kèm toàn bộ bài nộp và tệp (không khôi phục được). */
    @DELETE("api/assignments/{id}")
    Call<ApiResponse<Void>> deleteAssignment(@Path("id") long id);

    /** Nhắc các học viên chưa nộp. Trả về {"reminded": số người}. */
    @POST("api/assignments/{id}/remind-all")
    Call<ApiResponse<Map<String, Integer>>> remindAll(@Path("id") long id);

    /** Giảng viên thay tệp đề bài (hoặc thêm nếu bài chưa có). Backend tự xóa tệp cũ. */
    @Multipart
    @POST("api/assignments/{id}/attachment")
    Call<ApiResponse<AssignmentItem>> replaceAssignmentAttachment(@Path("id") long id,
                                                                  @Part MultipartBody.Part file);

    /** Giảng viên xóa tệp đề bài. */
    @DELETE("api/assignments/{id}/attachment")
    Call<ApiResponse<AssignmentItem>> removeAssignmentAttachment(@Path("id") long id);

    // === NOTIFICATION ===

    /** Thông báo của tôi, mới nhất trước, phân trang (page bắt đầu từ 0). */
    @GET("api/notifications")
    Call<ApiResponse<NotificationPage>> getNotifications(@Query("page") int page, @Query("size") int size);

    @GET("api/notifications")
    Call<ApiResponse<NotificationPage>> getNotifications(@Query("page") int page,
                                                         @Query("size") int size,
                                                         @Query("unreadOnly") Boolean unreadOnly,
                                                         @Query("type") String type);

    @GET("api/notifications/unread-count")
    Call<ApiResponse<UnreadCountResponse>> getUnreadCount();

    @PATCH("api/notifications/{id}/read")
    Call<ApiResponse<Void>> markNotificationRead(@Path("id") long id);

    @PATCH("api/notifications/read-all")
    Call<ApiResponse<Map<String, Integer>>> markAllNotificationsRead();

    @PATCH("api/notifications/read-all")
    Call<ApiResponse<Map<String, Integer>>> markAllNotificationsRead(@Query("type") String type);

    @DELETE("api/notifications/{id}")
    Call<ApiResponse<Void>> deleteNotification(@Path("id") long id);

    /** Đăng ký máy này nhận thông báo đẩy (gọi sau khi đăng nhập). */
    @POST("api/devices")
    Call<ApiResponse<Void>> registerDevice(@Body RegisterDeviceRequest body);

    /** Hủy đăng ký khi đăng xuất, để máy dùng chung không nhận thông báo của người cũ. */
    @DELETE("api/devices")
    Call<ApiResponse<Void>> unregisterDevice(@Query("token") String token);

    // === TUITION ===

    @GET("api/tuition/bills")
    Call<ApiResponse<List<TuitionBillItem>>> getTuitionBills();

    @GET("api/tuition/bills/{id}/vietqr")
    Call<ApiResponse<VietQrResponse>> getVietQr(@Path("id") long billId);

    @GET("api/tuition/receipts/{paymentId}")
    Call<ApiResponse<ReceiptResponse>> getReceipt(@Path("paymentId") long paymentId);

    // === ATTENDANCE ===

    @POST("api/attendance/sessions")
    Call<ApiResponse<AttendanceSessionItem>> createAttendanceSession(@Body CreateSessionRequest body);

    @POST("api/attendance/sessions/{id}/extend")
    Call<ApiResponse<AttendanceSessionItem>> extendAttendanceSession(@Path("id") long sessionId,
                                                                     @Body ExtendSessionRequest body);

    @GET("api/attendance/sessions/{id}/live")
    Call<ApiResponse<AttendanceLiveResponse>> getAttendanceLive(@Path("id") long sessionId);

    @POST("api/attendance/sessions/{id}/close")
    Call<ApiResponse<Void>> closeAttendanceSession(@Path("id") long sessionId);

    @PATCH("api/attendance/records")
    Call<ApiResponse<Void>> updateAttendanceRecord(@Body UpdateRecordRequest body);

    @GET("api/attendance/sessions")
    Call<ApiResponse<List<AttendanceSessionItem>>> getAttendanceSessions(@Query("courseId") long courseId);

    @GET("api/attendance/stats")
    Call<ApiResponse<AttendanceMatrixResponse>> getAttendanceStats(@Query("courseId") long courseId,
                                                                   @Query("from") String from,
                                                                   @Query("to") String to);

    @POST("api/attendance/check-in")
    Call<ApiResponse<CheckInResult>> checkInAttendance(@Body CheckInRequest body);

    @GET("api/attendance/mine")
    Call<ApiResponse<List<MyAttendanceRecord>>> getMyAttendance(@Query("courseId") long courseId);

    @GET("api/courses/{id}/lessons")
    Call<ApiResponse<List<LessonItem>>> getCourseLessons(@Path("id") long courseId);

    // === PAYROLL ===

    @GET("api/payroll")
    Call<ApiResponse<MyPayrollResponse>> getMyPayroll(@Query("month") String month);

    @GET("api/payroll/history")
    Call<ApiResponse<List<PayrollMonthSummary>>> getPayrollHistory(@Query("year") Integer year);

    @GET("api/payroll/bank-account")
    Call<ApiResponse<BankAccountDto>> getBankAccount();

    @PUT("api/payroll/bank-account")
    Call<ApiResponse<BankAccountDto>> updateBankAccount(@Body BankAccountDto body);

    // === QUIZ & QUIZ BANK ===

    @GET("api/quizzes/template")
    Call<ResponseBody> downloadQuizTemplate();

    @POST("api/courses/{courseId}/quizzes")
    Call<ApiResponse<QuizDto>> createQuiz(@Path("courseId") long courseId,
                                          @Body CreateQuizRequest body);

    @Multipart
    @POST("api/courses/{courseId}/quizzes/import")
    Call<ApiResponse<QuizImportResponse>> importQuiz(@Path("courseId") long courseId,
                                                     @Query("title") String title,
                                                     @Query("description") String description,
                                                     @Query("durationMinutes") Integer durationMinutes,
                                                     @Query("startTime") String startTime,
                                                     @Query("endTime") String endTime,
                                                     @Query("mode") String mode,
                                                     @Part MultipartBody.Part file);

    @Multipart
    @POST("api/courses/{courseId}/quizzes/import")
    Call<ApiResponse<QuizImportResponse>> importQuiz(@Path("courseId") long courseId,
                                                     @Query("title") String title,
                                                     @Query("description") String description,
                                                     @Query("durationMinutes") Integer durationMinutes,
                                                     @Query("startTime") String startTime,
                                                     @Query("endTime") String endTime,
                                                     @Query("mode") String mode,
                                                     @Query("defaultTopicId") Long defaultTopicId,
                                                     @Query("inheritPreviousTopic") Boolean inheritPreviousTopic,
                                                     @Part MultipartBody.Part file);

    @GET("api/courses/{courseId}/quizzes")
    Call<ApiResponse<List<QuizDto>>> getCourseQuizzes(@Path("courseId") long courseId);

    @GET("api/quizzes/{id}/preview")
    Call<ApiResponse<QuizDetailDto>> previewQuiz(@Path("id") long quizId);

    @PUT("api/quizzes/{id}")
    Call<ApiResponse<QuizDto>> updateQuiz(@Path("id") long quizId,
                                          @Body UpdateQuizRequest body);

    @PATCH("api/quizzes/{id}/deadline")
    Call<ApiResponse<QuizDto>> updateQuizDeadline(@Path("id") long quizId,
                                                  @Body UpdateQuizDeadlineRequest body);

    @PUT("api/quizzes/{id}/questions")
    Call<ApiResponse<QuizDetailDto>> replaceQuizQuestions(@Path("id") long quizId,
                                                          @Body ReplaceQuestionsRequest body);

    @Multipart
    @POST("api/quizzes/{id}/image")
    Call<ApiResponse<UploadedImageDto>> uploadQuizImage(@Path("id") long quizId,
                                                        @Part MultipartBody.Part file);

    @Multipart
    @POST("api/quizzes/{id}/images")
    Call<ApiResponse<BatchImagesUploadResponse>> uploadQuizBatchImages(@Path("id") long quizId,
                                                                       @Part List<MultipartBody.Part> files,
                                                                       @Part MultipartBody.Part zip);

    @POST("api/quizzes/{id}/publish")
    Call<ApiResponse<QuizDto>> publishQuiz(@Path("id") long quizId);

    @POST("api/quizzes/{id}/release-answers")
    Call<ApiResponse<QuizDto>> releaseQuizAnswers(@Path("id") long quizId);

    @DELETE("api/quizzes/{id}")
    Call<ApiResponse<Void>> deleteQuiz(@Path("id") long quizId);

    @GET("api/quizzes/{id}/results")
    Call<ApiResponse<QuizResultsDto>> getQuizResults(@Path("id") long quizId);

    @GET("api/quizzes/bank")
    Call<ApiResponse<List<QuizBankItemDto>>> getQuizBank(@Query("scope") String scope,
                                                         @Query("gradeLevel") String gradeLevel,
                                                         @Query("subject") String subject);

    @POST("api/quizzes/{id}/save-to-bank")
    Call<ApiResponse<QuizBankItemDto>> saveQuizToBank(@Path("id") long quizId,
                                                      @Body SaveToBankRequest body);

    @POST("api/quizzes/{id}/clone")
    Call<ApiResponse<QuizDto>> cloneQuizFromBank(@Path("id") long templateId,
                                                 @Body CloneQuizRequest body);

    @GET("api/quizzes/{id}/info")
    Call<ApiResponse<QuizDto>> getQuizInfo(@Path("id") long quizId);

    @GET("api/quizzes/{id}/my-attempts")
    Call<ApiResponse<List<QuizAttemptSummaryDto>>> getMyQuizAttempts(@Path("id") long quizId);

    @POST("api/quizzes/{id}/start")
    Call<ApiResponse<QuizSessionDto>> startQuiz(@Path("id") long quizId);

    @PUT("api/quiz-attempts/{id}/answers")
    Call<ApiResponse<Void>> saveQuizAnswer(@Path("id") long attemptId,
                                           @Body AnswerRequest body);

    @POST("api/quiz-attempts/{id}/check")
    Call<ApiResponse<QuestionCheckDto>> checkQuizQuestion(@Path("id") long attemptId,
                                                          @Body CheckQuestionRequest body);

    @POST("api/quiz-attempts/{id}/submit")
    Call<ApiResponse<QuizResultDto>> submitQuiz(@Path("id") long attemptId);

    @GET("api/quiz-attempts/{id}/review")
    Call<ApiResponse<QuizReviewDto>> reviewQuiz(@Path("id") long attemptId);

    // === LEAVE ===

    @GET("api/leave-requests/suggestions")
    Call<ApiResponse<List<LeaveSuggestionItem>>> getLeaveSuggestions(@Query("lessonId") long lessonId);

    @Multipart
    @POST("api/leave-requests/attachment")
    Call<ApiResponse<Map<String, String>>> uploadLeaveAttachment(@Part MultipartBody.Part file);

    @POST("api/leave-requests")
    Call<ApiResponse<LeaveRequestItem>> createLeaveRequest(@Body CreateLeaveRequest body);

    @GET("api/leave-requests/mine")
    Call<ApiResponse<List<LeaveRequestItem>>> getMyLeaveRequests();

    @GET("api/teacher/leave-requests")
    Call<ApiResponse<List<LeaveRequestItem>>> getTeacherLeaveRequests(@Query("status") String status);

    @PATCH("api/leave-requests/{id}/approve")
    Call<ApiResponse<LeaveRequestItem>> approveLeaveRequest(@Path("id") long id);

    @PATCH("api/leave-requests/{id}/reject")
    Call<ApiResponse<LeaveRequestItem>> rejectLeaveRequest(@Path("id") long id,
                                                           @Body LeaveReviewRequest body);

    // === GRADES ===

    @GET("api/me/grades")
    Call<ApiResponse<List<CourseGradesItem>>> getMyGrades(@Query("courseId") Long courseId);

    @GET("api/courses/{courseId}/grades")
    Call<ApiResponse<ClassGradesResponse>> getClassGrades(@Path("courseId") long courseId);
}
