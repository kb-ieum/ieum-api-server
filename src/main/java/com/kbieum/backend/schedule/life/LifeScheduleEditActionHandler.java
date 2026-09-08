package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.TaskProgressPort;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.node.StringNode;

@Component
@RequiredArgsConstructor
public class LifeScheduleEditActionHandler implements ActionHandler {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<String> UPDATE_FIELDS = List.of("title", "date", "time", "place");

    private final LifeScheduleService service;
    private final TaskProgressPort taskProgressPort;

    @Override
    public ActionId supports() {
        return ActionId.LIFE_04_SCHEDULE_EDIT;
    }

    @Override
    @Transactional
    public ActionOutcome complete(ActionRequest request) {
        Map<String, Object> fields = request.fields() == null ? Map.of() : request.fields();
        List<String> missing = requiredFields(fields);
        if (!missing.isEmpty()) {
            return awaiting("수정할 일정과 작업을 확인해 주세요.", missing);
        }

        String scheduleId = text(fields.get("schedule"));
        String operation = text(fields.get("operation"));
        if ("delete".equals(operation)) {
            return delete(request, scheduleId);
        }
        if (!"update".equals(operation)) {
            return failed("일정은 수정하거나 삭제할 수 있어요. 작업을 다시 확인해 주세요.");
        }
        if (UPDATE_FIELDS.stream().noneMatch(field -> hasValue(fields.get(field)))) {
            return awaiting("어떤 내용을 바꿀지 말씀해 주세요.", UPDATE_FIELDS);
        }

        try {
            service.update(request.userId(), scheduleId, patch(fields));
            taskProgressPort.completeStep(request.progressId());
            return completed("네, 일정을 수정했어요.");
        } catch (ApiException | DateTimeException exception) {
            return failed("일정을 수정하지 못했어요. 대상과 변경 내용을 다시 확인해 주세요.");
        }
    }

    private ActionOutcome delete(ActionRequest request, String scheduleId) {
        try {
            service.delete(request.userId(), scheduleId);
            taskProgressPort.completeStep(request.progressId());
            return completed("네, 일정을 삭제했어요.");
        } catch (ApiException exception) {
            return failed("그 일정을 찾을 수 없어요. 다시 확인해 주세요.");
        }
    }

    private static SchedulePatchRequest patch(Map<String, Object> fields) {
        String title = optionalText(fields.get("title"));
        LocalDate date = optionalDate(fields.get("date"));
        String time = optionalTime(fields.get("time"));
        String place = optionalText(fields.get("place"));
        return new SchedulePatchRequest(
                title,
                null,
                date,
                time == null ? null : StringNode.valueOf(time),
                place == null ? null : StringNode.valueOf(place));
    }

    private static List<String> requiredFields(Map<String, Object> fields) {
        List<String> missing = new ArrayList<>();
        if (!hasValue(fields.get("schedule"))) {
            missing.add("schedule");
        }
        if (!hasValue(fields.get("operation"))) {
            missing.add("operation");
        }
        return List.copyOf(missing);
    }

    private static LocalDate optionalDate(Object value) {
        String text = optionalText(value);
        return text == null ? null : LocalDate.parse(text);
    }

    private static String optionalTime(Object value) {
        String text = optionalText(value);
        if (text == null) {
            return null;
        }
        return LocalTime.parse(text, TIME_FORMAT).format(TIME_FORMAT);
    }

    private static String optionalText(Object value) {
        return hasValue(value) ? String.valueOf(value).trim() : null;
    }

    private static String text(Object value) {
        return String.valueOf(value).trim();
    }

    private static boolean hasValue(Object value) {
        return value != null && !String.valueOf(value).isBlank();
    }

    private static ActionOutcome awaiting(String message, List<String> fields) {
        return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT, message, null, fields);
    }

    private static ActionOutcome completed(String message) {
        return new ActionOutcome(ActionOutcome.Status.COMPLETED, message, null, List.of());
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }
}
