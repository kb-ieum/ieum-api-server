-- 레인 B. 울진지점 주간 운영 템플릿.
-- 월요일=0, 월~금 09:00~16:00, 직원 2명, 30분 단위, 슬롯당 2명.
-- 점심시간 12:00~13:00 제외는 OrganizationSlotGenerator가 담당한다.

INSERT INTO org_weekly_schedule
    (schedule_id, org_id, day_of_week, start_time, end_time,
     assigned_staff_count, slot_unit_minutes, capacity_per_slot)
VALUES
    ('ows_org_1_mon', 'org_1', 0, '09:00', '16:00', 2, 30, 2),
    ('ows_org_1_tue', 'org_1', 1, '09:00', '16:00', 2, 30, 2),
    ('ows_org_1_wed', 'org_1', 2, '09:00', '16:00', 2, 30, 2),
    ('ows_org_1_thu', 'org_1', 3, '09:00', '16:00', 2, 30, 2),
    ('ows_org_1_fri', 'org_1', 4, '09:00', '16:00', 2, 30, 2);
