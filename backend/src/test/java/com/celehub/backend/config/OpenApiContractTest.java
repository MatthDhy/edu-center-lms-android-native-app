package com.celehub.backend.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocSecurityConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.celehub.backend.course.AdminCourseController;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.EnrollmentService;
import com.celehub.backend.course.LessonService;
import com.celehub.backend.notification.AdminNotificationController;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizBankController;
import com.celehub.backend.quiz.QuizBankService;
import com.celehub.backend.quiz.QuizController;
import com.celehub.backend.quiz.QuizService;
import com.celehub.backend.security.JsonErrorWriter;
import com.celehub.backend.security.JwtService;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.tuition.AdminFinanceController;
import com.celehub.backend.tuition.BankWebhookController;
import com.celehub.backend.tuition.FinanceQueryService;
import com.celehub.backend.tuition.TuitionReminderService;
import com.celehub.backend.tuition.TuitionService;
import com.celehub.backend.user.AdminUserController;
import com.celehub.backend.user.UserRepository;
import com.celehub.backend.user.UserService;

@WebMvcTest(
        controllers = {
                AdminFinanceController.class,
                AdminNotificationController.class,
                AdminUserController.class,
                AdminCourseController.class,
                QuizController.class,
                QuizBankController.class,
                BankWebhookController.class
        },
        properties = {
                "app.bank.webhook-secret=test-secret",
                "app.cors.allowed-origin-patterns=https://*.celehub.edu.vn"
        })
@Import({OpenApiConfig.class, SecurityConfig.class, JsonErrorWriter.class})
@ImportAutoConfiguration(classes = {
        SpringDocConfiguration.class,
        SpringDocConfigProperties.class,
        SpringDocSecurityConfiguration.class,
        SpringDocWebMvcConfiguration.class,
        MultipleOpenApiSupportConfiguration.class
})
class OpenApiContractTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JwtService jwtService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private TuitionService tuitionService;
    @MockitoBean private FinanceQueryService financeQueryService;
    @MockitoBean private TuitionReminderService tuitionReminderService;
    @MockitoBean private NotificationService notificationService;
    @MockitoBean private StorageService storageService;
    @MockitoBean private ImageProcessor imageProcessor;
    @MockitoBean private UserService userService;
    @MockitoBean private CourseService courseService;
    @MockitoBean private LessonService lessonService;
    @MockitoBean private EnrollmentService enrollmentService;
    @MockitoBean private QuizService quizService;
    @MockitoBean private QuizBankService quizBankService;

    @Test
    void openApiDocs_exposesAllP1P4P6EndpointsWithoutSchemaErrors() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"/api/admin/tuition/unmatched\"")))
                .andExpect(content().string(containsString("\"/api/admin/notifications/broadcasts\"")))
                .andExpect(content().string(containsString("\"/api/admin/users/{id}\"")))
                .andExpect(content().string(containsString("\"/api/admin/courses/{id}\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/image\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/images\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/my-attempts\"")))
                .andExpect(content().string(containsString("\"/api/quiz-attempts/{id}/check\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/release-answers\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/bank\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/save-to-bank\"")))
                .andExpect(content().string(containsString("\"/api/quizzes/{id}/clone\"")))
                .andExpect(content().string(containsString("\"/api/admin/quizzes/bank\"")))
                .andExpect(content().string(containsString("\"/api/admin/quizzes/{id}/shares\"")))
                .andExpect(content().string(containsString("\"/api/webhooks/bank\"")));
    }
}
