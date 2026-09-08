package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AddressPort;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class LifeScheduleService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Set<String> FINANCIAL_CATEGORIES = Set.of(
            "연금", "카드값", "공과금", "예적금만기", "대출상환", "보험료");

    private final LifeScheduleRepository repository;
    private final AddressPort addressPort;
    private final Clock clock;

    @Value("${app.notify.daily-send-at}")
    private LocalTime dailySendAt;

    @Value("${app.notify.financial-lead-days}")
    private long financialLeadDays;

    @Transactional(readOnly = true)
    public ScheduleResponse.ListResponse findAll(String userId, LocalDate from) {
        LocalDate start = from == null ? LocalDate.now(clock.withZone(SEOUL)) : from;
        return new ScheduleResponse.ListResponse(
                repository.findAll(userId, start).stream()
                        .map(this::toItem)
                        .toList());
    }

    @Transactional(readOnly = true)
    public ScheduleResponse.Detail findOne(String userId, String scheduleId) {
        return toDetail(repository.findById(userId, scheduleId));
    }

    @Transactional
    public ScheduleResponse.Detail update(
            String userId,
            String scheduleId,
            SchedulePatchRequest request
    ) {
        if (request == null || !request.hasChanges()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "수정할 일정 값이 필요합니다");
        }
        LifeSchedule current = repository.findById(userId, scheduleId);
        String title = request.title() == null ? current.title() : requireText(request.title(), "title");
        String category = request.category() == null
                ? current.category() : requireText(request.category(), "category");
        LocalDate date = request.eventDate() == null ? current.eventDate() : request.eventDate();
        LocalTime time = request.eventTime() == null
                ? current.eventTime() : parseTime(request.eventTime());
        String addressId = request.address() == null
                ? current.addressId() : parseAddressId(request.address());

        return toDetail(repository.update(
                userId, scheduleId, title, category, date, time, addressId));
    }

    @Transactional
    public void delete(String userId, String scheduleId) {
        repository.delete(userId, scheduleId);
    }

    private ScheduleResponse.Item toItem(LifeSchedule schedule) {
        ScheduleResponse.Address address = address(schedule);
        return new ScheduleResponse.Item(
                schedule.scheduleId(), schedule.title(), schedule.category(), schedule.source(),
                schedule.eventDate(), formatTime(schedule.eventTime()), display(schedule), address,
                notification(schedule));
    }

    private ScheduleResponse.Detail toDetail(LifeSchedule schedule) {
        ScheduleResponse.Address address = address(schedule);
        OffsetDateTime createdAt = schedule.createdAt()
                .atZoneSameInstant(SEOUL).toOffsetDateTime();
        return new ScheduleResponse.Detail(
                schedule.scheduleId(), schedule.title(), schedule.category(), schedule.source(),
                schedule.eventDate(), formatTime(schedule.eventTime()), display(schedule), address,
                notification(schedule), createdAt);
    }

    private ScheduleResponse.Address address(LifeSchedule schedule) {
        if (schedule.addressId() == null) {
            return null;
        }
        AddressPort.AddressView address = addressPort.findById(schedule.addressId())
                .orElseThrow(() -> new ApiException(
                        ErrorCode.INTERNAL_ERROR, "일정에 연결된 주소를 찾을 수 없습니다"));
        return new ScheduleResponse.Address(
                address.addressId(), address.addressText(), address.lat(), address.lng());
    }


    private ScheduleResponse.Notification notification(LifeSchedule schedule) {
        return new ScheduleResponse.Notification(
                notificationAt(schedule), schedule.notificationSent());
    }

    private OffsetDateTime notificationAt(LifeSchedule schedule) {
        LocalDate date = FINANCIAL_CATEGORIES.contains(schedule.category())
                ? schedule.eventDate().minusDays(financialLeadDays)
                : schedule.eventDate();
        return date.atTime(dailySendAt).atZone(SEOUL).toOffsetDateTime();
    }

    private static String display(LifeSchedule schedule) {
        String day = schedule.eventDate().getDayOfWeek()
                .getDisplayName(TextStyle.SHORT, Locale.KOREAN);
        String date = schedule.eventDate().format(DateTimeFormatter.ofPattern("M월 d일"));
        if (schedule.eventTime() == null) {
            return date + " (" + day + ")";
        }
        int hour = schedule.eventTime().getHour() % 12 == 0
                ? 12 : schedule.eventTime().getHour() % 12;
        String period = schedule.eventTime().getHour() < 12 ? "오전" : "오후";
        String minute = schedule.eventTime().getMinute() == 0
                ? "" : " " + schedule.eventTime().getMinute() + "분";
        return date + " (" + day + ") " + period + " " + hour + "시" + minute;
    }

    private static String formatTime(LocalTime value) {
        return value == null ? null : value.format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private static LocalTime parseTime(JsonNode value) {
        if (value.isNull()) {
            return null;
        }
        if (!value.isString()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "event_time은 HH:mm 문자열이어야 합니다");
        }
        try {
            return LocalTime.parse(value.stringValue(), DateTimeFormatter.ofPattern("HH:mm"));
        } catch (DateTimeException exception) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "event_time은 HH:mm 형식이어야 합니다");
        }
    }

    private String parseAddressId(JsonNode value) {
        if (value.isNull()) {
            return null;
        }
        if (!value.isString() || value.stringValue().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "address는 address_id 문자열 또는 null이어야 합니다");
        }
        String addressId = value.stringValue().trim();
        if (addressPort.findById(addressId).isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "존재하지 않는 장소입니다");
        }
        return addressId;
    }

    private static String requireText(String value, String field) {
        if (value.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, field + "은 빈 값일 수 없습니다");
        }
        return value;
    }
}
