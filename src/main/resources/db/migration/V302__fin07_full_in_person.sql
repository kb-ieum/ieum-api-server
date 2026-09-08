-- FR-S-FIN-07(통장 재발급): 혼합형(원격 신청 + 대면 수령) 2단계 → 완전대면 1단계.
-- 근거: kb-algorithm-study/ieum-spec#2, kb-algorithm-study/ieum-api-server#101/#102.
--
-- 원격 신청(SELF_AUTH, 접수번호 발급)을 없애고 FR-S-FIN-08~10(상담 예약)과 같은 패턴으로
-- 통일한다 — 예약 의사 확인 → 서버가 지점·슬롯을 자동 선택해 초안 제시 → 사용자 확정.
-- FIN_07_REISSUE_PICKUP은 더 이상 어떤 task_step에서도 쓰이지 않는다(row는 VIDEO_CALL·
-- E_SIGNATURE와 같은 이유로 action_master에 남긴다 — enum ActionId는 닫힌 집합이라 지우지
-- 않는다).

-- 단계2(실물 수령)의 게이트는 원래 없었다 — 삭제 대상은 단계1의 SELF_AUTH뿐.
DELETE FROM task_step_gate WHERE step_id = 'st_fin_07_1' AND action_id = 'SELF_AUTH';

-- 단계2(실물 수령) row 삭제 — 완전대면 1단계로 통합.
DELETE FROM task_step WHERE step_id = 'st_fin_07_2';

-- 단계1을 유일한 단계로 재정의: 이름을 "신청"에서 업무명 그대로로, 옛 단계2의 방문
-- 소요시간(10분)을 여기로 옮긴다.
UPDATE task_step
SET name = '통장 재발급',
    expected_duration_min = 10
WHERE step_id = 'st_fin_07_1';

-- FIN_07_REISSUE_APPLY: SELF_AUTH로 원격 실행되던 action에서, FIN_08_CONSULT_PRODUCT와
-- 같은 완전대면 action으로. feasible='N'이라 클라이언트에 내려가지 않고 서버가 곧바로
-- VISIT-02 초안 생성으로 간다.
UPDATE action_master
SET feasible = 'N',
    failure_mode = NULL
WHERE action_id = 'FIN_07_REISSUE_APPLY';
