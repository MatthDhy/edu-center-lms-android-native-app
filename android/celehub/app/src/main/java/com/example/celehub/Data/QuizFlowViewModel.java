package com.example.celehub.Data;

import androidx.lifecycle.ViewModel;

import com.example.celehub.Model.QuestionCheckDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizImportResponse;
import com.example.celehub.Model.QuizQuestionInput;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizSessionDto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Chia sẻ trạng thái soạn đề & làm bài quiz giữa các màn hình. */
public class QuizFlowViewModel extends ViewModel {

    private Long activeQuizId;
    private Long activeCourseId;
    private Long activeCourseCurriculumRootId;
    private QuizDto activeQuiz;
    private final List<QuizQuestionInput> questions = new ArrayList<>();
    private QuizImportResponse importResult;
    private boolean needRefreshQuizList;

    private QuizSessionDto activeSession;
    private String activeQuizEndTime;
    private QuizResultDto lastResult;
    private PlayerRuntimeState playerState;

    public Long getActiveQuizId() { return activeQuizId; }
    public void setActiveQuizId(Long activeQuizId) { this.activeQuizId = activeQuizId; }

    public Long getActiveCourseId() { return activeCourseId; }
    public void setActiveCourseId(Long activeCourseId) { this.activeCourseId = activeCourseId; }

    public Long getActiveCourseCurriculumRootId() { return activeCourseCurriculumRootId; }
    public void setActiveCourseCurriculumRootId(Long activeCourseCurriculumRootId) {
        this.activeCourseCurriculumRootId = activeCourseCurriculumRootId;
    }

    public QuizDto getActiveQuiz() { return activeQuiz; }
    public void setActiveQuiz(QuizDto activeQuiz) { this.activeQuiz = activeQuiz; }

    public List<QuizQuestionInput> getQuestions() { return questions; }

    public void setQuestions(List<QuizQuestionInput> list) {
        questions.clear();
        if (list != null) questions.addAll(list);
    }

    public QuizImportResponse getImportResult() { return importResult; }
    public void setImportResult(QuizImportResponse importResult) { this.importResult = importResult; }

    public boolean consumeRefreshQuizList() {
        boolean v = needRefreshQuizList;
        needRefreshQuizList = false;
        return v;
    }

    public void markRefreshQuizList() { this.needRefreshQuizList = true; }

    public QuizSessionDto getActiveSession() { return activeSession; }
    public void setActiveSession(QuizSessionDto activeSession) {
        this.activeSession = activeSession;
        if (activeSession == null) {
            this.playerState = null;
        }
    }

    public PlayerRuntimeState getOrCreatePlayerState(long attemptId) {
        if (playerState == null || playerState.attemptId != attemptId) {
            playerState = new PlayerRuntimeState(attemptId);
        }
        return playerState;
    }

    public PlayerRuntimeState getPlayerState() { return playerState; }
    public void clearPlayerState() { this.playerState = null; }

    public static class PlayerAnswerSnapshot {
        public Long selectedOptionId;
        public final Map<Long, Boolean> tfChoices = new HashMap<>();
        public String answerText;
    }

    public static class PlayerRuntimeState {
        public final long attemptId;
        public boolean initialized;
        public int currentIndex;
        public long deadlineElapsedMs;
        public final Map<Long, PlayerAnswerSnapshot> answers = new HashMap<>();
        public final Map<Long, QuestionCheckDto> checkedQuestions = new HashMap<>();
        public final Set<Long> flaggedIds = new HashSet<>();

        public PlayerRuntimeState(long attemptId) {
            this.attemptId = attemptId;
        }
    }

    public String getActiveQuizEndTime() { return activeQuizEndTime; }
    public void setActiveQuizEndTime(String activeQuizEndTime) { this.activeQuizEndTime = activeQuizEndTime; }

    public QuizResultDto getLastResult() { return lastResult; }
    public void setLastResult(QuizResultDto lastResult) { this.lastResult = lastResult; }
}
