package com.kbieum.backend.nlu.llm;

import com.kbieum.backend.contract.port.SchedulePort;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 턴 컨텍스트(매 턴 변동) 조립 — docs/backend/04-conversation-pipeline.md 3-2절 하단 상자. */
final class UserPromptBuilder {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private UserPromptBuilder() {
    }

    static String build(TurnParseRequest request) {
        StringBuilder text = new StringBuilder();

        text.append("오늘: ").append(request.today().format(DATE))
                .append(" (").append(dayOfWeekKorean(request.today())).append(")\n");

        text.append("최근 대화:\n");
        List<String> recentTurns = request.recentTurns();
        if (recentTurns == null || recentTurns.isEmpty()) {
            text.append("(없음)\n");
        } else {
            for (String turn : recentTurns) {
                text.append("- ").append(turn).append('\n');
            }
        }

        text.append("마지막 시스템 질문: ")
                .append(request.lastSystemQuestion() == null ? "(없음)" : request.lastSystemQuestion())
                .append('\n');

        if (request.inProgressTaskTypeId() == null) {
            text.append("진행중 업무: (없음)\n");
        } else {
            text.append("진행중 업무: ").append(request.inProgressTaskTypeId())
                    .append(" / 채워진 필드: ").append(renderFields(request.inProgressFields()))
                    .append('\n');
        }

        text.append("다가오는 일정(schedule_id=날짜 시간 제목): ")
                .append(renderUpcomingSchedules(request.upcomingSchedules()))
                .append('\n');

        text.append("새 발화(정규화): ").append(request.normalizedText()).append('\n');
        text.append("새 발화(원문): ").append(request.rawText());

        return text.toString();
    }

    private static String renderUpcomingSchedules(List<SchedulePort.UpcomingScheduleView> schedules) {
        if (schedules == null || schedules.isEmpty()) {
            return "(없음)";
        }
        StringBuilder text = new StringBuilder();
        for (SchedulePort.UpcomingScheduleView schedule : schedules) {
            if (!text.isEmpty()) {
                text.append("; ");
            }
            text.append(schedule.scheduleId()).append('=').append(schedule.date());
            if (schedule.time() != null) {
                text.append(' ').append(schedule.time());
            }
            text.append(' ').append(schedule.title());
        }
        return text.toString();
    }

    private static String renderFields(Map<String, Object> fields) {
        if (fields == null || fields.isEmpty()) {
            return "(없음)";
        }
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            if (!text.isEmpty()) {
                text.append(", ");
            }
            text.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return text.toString();
    }

    private static String dayOfWeekKorean(LocalDate date) {
        return date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN);
    }
}
