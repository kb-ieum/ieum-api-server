package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AddressPort;
import com.kbieum.backend.contract.port.TaskProgressPort;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class LifeScheduleCreateActionHandler implements ActionHandler {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String COMPLETED_MESSAGE =
            "네, 적어뒀어요. 다녀오시고 좀 어떠신지도 알려주세요.";

    private final LifeScheduleRepository repository;
    private final AddressPort addressPort;
    private final TaskProgressPort taskProgressPort;

    @Override
    public ActionId supports() {
        return ActionId.LIFE_01_SCHEDULE;
    }

    @Override
    @Transactional
    public ActionOutcome complete(ActionRequest request) {
        Map<String, Object> fields = request.fields() == null ? Map.of() : request.fields();
        List<String> missing = missingFields(fields);
        if (!missing.isEmpty()) {
            return new ActionOutcome(
                    ActionOutcome.Status.AWAITING_INPUT,
                    "일정 제목과 날짜를 확인해 주세요.",
                    null,
                    missing);
        }

        try {
            String title = requiredText(fields.get("title"), "title");
            LocalDate date = parseDate(fields.get("date"));
            LocalTime time = parseTime(fields.get("time"));
            String addressId = parseAddressId(fields.get("place"));
            String scheduleId = scheduleId(request);

            repository.createManual(scheduleId, request.userId(), title, date, time, addressId);
            taskProgressPort.completeStep(request.progressId());
            return new ActionOutcome(
                    ActionOutcome.Status.COMPLETED,
                    COMPLETED_MESSAGE,
                    null,
                    List.of());
        } catch (ApiException exception) {
            return new ActionOutcome(
                    ActionOutcome.Status.FAILED,
                    "일정을 등록하지 못했어요. 내용을 다시 확인해 주세요.",
                    null,
                    List.of());
        }
    }

    private static List<String> missingFields(Map<String, Object> fields) {
        List<String> missing = new ArrayList<>();
        if (!hasText(fields.get("title"))) {
            missing.add("title");
        }
        if (!hasText(fields.get("date"))) {
            missing.add("date");
        }
        return List.copyOf(missing);
    }

    private static boolean hasText(Object value) {
        return value != null && !String.valueOf(value).isBlank();
    }

    private static String requiredText(Object value, String field) {
        if (!hasText(value)) {
            throw validation(field + " 값이 필요합니다");
        }
        return String.valueOf(value).trim();
    }

    private static LocalDate parseDate(Object value) {
        try {
            return LocalDate.parse(requiredText(value, "date"));
        } catch (DateTimeException exception) {
            throw validation("date는 YYYY-MM-DD 형식이어야 합니다");
        }
    }

    private static LocalTime parseTime(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(String.valueOf(value), TIME_FORMAT);
        } catch (DateTimeException exception) {
            throw validation("time은 HH:mm 형식이어야 합니다");
        }
    }

    private String parseAddressId(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (!(value instanceof String addressId)) {
            throw validation("place는 address_id 문자열이어야 합니다");
        }
        String normalized = addressId.trim();
        if (addressPort.findById(normalized).isEmpty()) {
            throw validation("존재하지 않는 장소입니다");
        }
        return normalized;
    }

    private static String scheduleId(ActionRequest request) {
        String source = request.actionProgressId() == null
                ? request.userId() + "|" + request.sessionId() + "|" + UUID.randomUUID()
                : request.userId() + "|" + request.actionProgressId().value();
        return "sc_" + UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
    }

    private static ApiException validation(String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, message);
    }
}
