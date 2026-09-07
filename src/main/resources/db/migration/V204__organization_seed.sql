-- 레인 B. 지역 소외 방문 최적화 시나리오용 실제 KB국민은행 지점 3곳.
-- org_1: 울진 거주지 최근접 / org_2: 강릉의료원 반경 1.5km / org_3: 먼 대조군.
-- 주간 운영 일정은 assigned_staff_count가 입력된 뒤 별도 마이그레이션으로 시드한다.

INSERT INTO place (place_id, name, address, lat, lng)
VALUES
    ('pl_org_1', 'KB국민은행 울진지점', '경상북도 울진군 울진읍 울진중앙로 138-8', 36.9939106, 129.4020051),
    ('pl_org_2', 'KB국민은행 강릉지점', '강원특별자치도 강릉시 금성로 48', 37.7521772, 128.8964791),
    ('pl_org_3', 'KB국민은행 남원지점', '전북특별자치도 남원시 광한서로 64', 35.4067820, 127.3783500);

INSERT INTO organization (org_id, org_type, name, place_id)
VALUES
    ('org_1', 'bank_branch', 'KB국민은행 울진지점', 'pl_org_1'),
    ('org_2', 'bank_branch', 'KB국민은행 강릉지점', 'pl_org_2'),
    ('org_3', 'bank_branch', 'KB국민은행 남원지점', 'pl_org_3');
