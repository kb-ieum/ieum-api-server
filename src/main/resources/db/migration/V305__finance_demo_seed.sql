-- 이슈 #57. 데모 금융 목데이터.
-- 날짜는 docs/backend/08-seed-config-ops.md 규칙에 따라 실행일 기준으로 계산한다.

INSERT INTO "user" (user_id, phone_number, name, signup_at)
VALUES
    ('us_demo_a', '01011110001', '박정순', CURRENT_TIMESTAMP),
    ('us_demo_b', '01011110002', '김순자', CURRENT_TIMESTAMP),
    ('us_demo_c', '01011110003', '이말녀', CURRENT_TIMESTAMP)
ON CONFLICT (phone_number) DO NOTHING;

INSERT INTO account_consent
    (consent_id, user_id, consent_type, consented_at, consent_expires_at, status)
SELECT 'consent_' || suffix || '_' || consent_type, u.user_id, consent_type,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '1 year', 'active'
FROM (VALUES
    ('01011110001', 'a'), ('01011110002', 'b'), ('01011110003', 'c')
) persona(phone_number, suffix)
JOIN "user" u USING (phone_number)
CROSS JOIN (VALUES ('inquiry'), ('transfer')) types(consent_type);

INSERT INTO account
    (account_id, user_id, last_synced_consent_id, bank_name, account_number_masked,
     account_type, balance, is_representative, created_at, updated_at)
SELECT 'ac_demo_' || suffix, u.user_id, 'consent_' || suffix || '_inquiry',
       '국민은행', account_number, '입출금', 320000, TRUE,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a', '1234-**-****01'),
    ('01011110002', 'b', '1234-**-****02'),
    ('01011110003', 'c', '1234-**-****03')
) persona(phone_number, suffix, account_number)
JOIN "user" u USING (phone_number);

UPDATE "user" u
SET representative_account_id = a.account_id
FROM account a
WHERE a.user_id = u.user_id AND a.is_representative;

INSERT INTO "transaction"
    (transaction_id, account_id, task_instance_id, idempotency_key, status,
     transaction_type, amount, counterparty_name, memo, transacted_at, balance_after)
SELECT 'tx_demo_' || suffix || '_' || tx_no, 'ac_demo_' || suffix,
       NULL, NULL, 'completed', tx_type, amount, counterparty, NULL,
       CURRENT_TIMESTAMP - days_ago * INTERVAL '1 day', balance_after
FROM (VALUES ('a'), ('b'), ('c')) persona(suffix)
CROSS JOIN (VALUES
    ('1', '입금', 850000::NUMERIC, '국민연금공단', 3, 320000::NUMERIC),
    ('2', '출금',  42300::NUMERIC, '전기요금',     5,  -530000::NUMERIC),
    ('3', '출금',  31500::NUMERIC, '○○마트',       9,  -487700::NUMERIC)
) tx(tx_no, tx_type, amount, counterparty, days_ago, balance_after);

INSERT INTO card
    (card_id, user_id, card_company, card_name, card_number_masked, payment_due_day, created_at)
SELECT 'cd_demo_' || suffix, u.user_id, 'KB국민카드', '굿데이 카드',
       '1234-**-****-' || last_four,
       LEAST(EXTRACT(DAY FROM (date_trunc('month', CURRENT_DATE) + INTERVAL '1 month - 1 day'))::INTEGER,
             EXTRACT(DAY FROM CURRENT_DATE)::INTEGER + 5),
       CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a', '1001'), ('01011110002', 'b', '1002'), ('01011110003', 'c', '1003')
) persona(phone_number, suffix, last_four)
JOIN "user" u USING (phone_number);

INSERT INTO card_transaction (card_tx_id, card_id, merchant_name, amount, approved_at)
SELECT 'ctx_demo_' || suffix, 'cd_demo_' || suffix, '○○마트', 32400,
       CURRENT_TIMESTAMP - INTERVAL '2 days'
FROM (VALUES ('a'), ('b'), ('c')) persona(suffix);

INSERT INTO insurance_policy
    (policy_id, user_id, insurer_name, product_name, premium_amount,
     payment_status, next_payment_date, created_at)
SELECT 'ip_demo_' || suffix, u.user_id, 'KB손해보험', '건강보험', 65000,
       '정상납입', CURRENT_DATE + 19, CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a'), ('01011110002', 'b'), ('01011110003', 'c')
) persona(phone_number, suffix)
JOIN "user" u USING (phone_number);

INSERT INTO favorite_recipient
    (favorite_id, user_id, alias, account_number, bank_name, holder_name, created_at)
SELECT 'fv_demo_daughter', user_id, '딸', '123456789012', '국민은행', '홍○○', CURRENT_TIMESTAMP
FROM "user"
WHERE phone_number = '01011110001';
