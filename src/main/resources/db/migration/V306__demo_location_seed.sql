-- 해커톤 발표 시나리오의 고정 장소 목데이터.
-- 거주자는 가상이며, 장소 좌표는 docs/backend/08-seed-config-ops.md 1-3절이 출처다.
-- 병원 일정은 시나리오 1에서 대화로 등록하므로 여기서 미리 생성하지 않는다.

INSERT INTO address (address_id, address_text, lat, lng)
VALUES
    ('ad_demo_home',
     '경상북도 울진군 매화면 기양1리',
     36.9055133, 129.3727583),
    ('ad_demo_hospital',
     '경상북도 울진군 울진읍 울진중앙로 136, 울진농협 3층',
     36.9937250, 129.4015256);

UPDATE "user"
SET home_address_id = 'ad_demo_home'
WHERE phone_number = '01011110001';
