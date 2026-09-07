-- 레인 B. 울진 생활권 방문 시나리오용 실제 KB국민은행 지점 1곳.
-- 데모 거주지와 병원 일정은 모두 울진지점 반경 1.5km 안에 둔다.
-- 주간 운영 일정은 assigned_staff_count가 입력된 뒤 별도 마이그레이션으로 시드한다.

INSERT INTO place (place_id, name, address, lat, lng)
VALUES
    ('pl_org_1', 'KB국민은행 울진지점', '경상북도 울진군 울진읍 울진중앙로 138-8', 36.9939106, 129.4020051);

INSERT INTO organization (org_id, org_type, name, place_id)
VALUES
    ('org_1', 'bank_branch', 'KB국민은행 울진지점', 'pl_org_1');
