-- LIFE_04_SCHEDULE_EDIT 음성 수정·삭제 계약.
-- time/place 값 제거는 음성 action 범위에서 제외하고 일정 상세 PATCH에서 처리한다.
UPDATE action_master
SET field_schema =
    '[{"key":"schedule","label":"일정","type":"ref","required":true},
      {"key":"operation","label":"작업","type":"choice","required":true},
      {"key":"title","label":"제목","type":"text","required":false},
      {"key":"date","label":"날짜","type":"date","required":false},
      {"key":"time","label":"시간","type":"time","required":false},
      {"key":"place","label":"장소","type":"place","required":false}]'::jsonb
WHERE action_id = 'LIFE_04_SCHEDULE_EDIT';
