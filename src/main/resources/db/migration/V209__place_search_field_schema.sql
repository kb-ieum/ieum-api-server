-- PLACE_SEARCH 정본 필드는 selected_org_id 하나이며 후보 목록은 읽기 전용 표시값이다.
UPDATE action_master
SET field_schema =
    '[{"key":"selected_org_id","label":"지점","type":"choice","required":true,"persist":true}]'::jsonb
WHERE action_id = 'PLACE_SEARCH';
