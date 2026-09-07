-- 레인 A. ACTION_MASTER.field_schema에 필드별 한글 label을 채운다.
-- docs/backend/03-database.md 3절 스키마: field_schema JSONB [{key, label, type, required, persist}]
-- V101에서는 "노션 「10. 용어집」 확정 전이라 지어내지 않는다"며 label을 비워뒀는데,
-- recipient/amount 두 개만 docs/05-next-data-schemas.md 1절 예시로 값이 있고 나머지는
-- 없다. 나머지 7개 필드는 이 마이그레이션이 임시로 붙인 값이다 — docs/02-glossary-and-ids.md
-- 7절의 금칙어(인증/이체·출금/승인·실행/비대면·대면)는 피했다. 노션 확정 전까지의 잠정값이고,
-- 확정되면 이 마이그레이션 값을 갈아치우는 새 마이그레이션을 추가한다(이 파일을 고치지 않는다).
--
-- 🔲 cycle(자동이체 주기)의 options는 여기 포함하지 않았다 — "매월 25일"처럼 실제로 고를 수
--   있는 값 목록 자체가 노션에 없다. label만 채운다.
-- persist는 여기서 다루지 않는다 — 지금 seed에 secret 타입 필드가 없어 기본값(true)으로
--   충분하다.

UPDATE action_master SET field_schema =
    '[{"key":"candidate","label":"후보 지점","type":"choice","required":true}]'::jsonb
    WHERE action_id = 'PLACE_SEARCH';

UPDATE action_master SET field_schema =
    '[{"key":"recipient","label":"받는 분","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true}]'::jsonb
    WHERE action_id = 'FIN_04_TRANSFER';

UPDATE action_master SET field_schema =
    '[{"key":"payee","label":"받는 곳","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true}]'::jsonb
    WHERE action_id = 'FIN_05_BILLPAY';

UPDATE action_master SET field_schema =
    '[{"key":"payee","label":"받는 곳","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true},
      {"key":"cycle","label":"보내는 주기","type":"enum","required":true}]'::jsonb
    WHERE action_id = 'FIN_06_AUTOPAY';

UPDATE action_master SET field_schema =
    '[{"key":"alias","label":"별칭","type":"text","required":true},
      {"key":"account_number","label":"계좌번호","type":"account_no","required":true}]'::jsonb
    WHERE action_id = 'FIN_11_FAVORITE';

UPDATE action_master SET field_schema =
    '[{"key":"account","label":"계좌","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'FIN_12_MAIN_ACCOUNT';

UPDATE action_master SET field_schema =
    '[{"key":"reservation","label":"예약","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'FIN_13_CANCEL_RESERVATION';

UPDATE action_master SET field_schema =
    '[{"key":"title","label":"제목","type":"text","required":true},
      {"key":"date","label":"날짜","type":"date","required":true}]'::jsonb
    WHERE action_id = 'LIFE_01_SCHEDULE';

UPDATE action_master SET field_schema =
    '[{"key":"schedule","label":"일정","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'LIFE_04_SCHEDULE_EDIT';
