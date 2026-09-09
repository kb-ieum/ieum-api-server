package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test-only-not-a-real-key",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Transactional
class FinancePersistenceTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void 세_페르소나의_대표계좌와_활성동의가_시드된다() {
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM account
                WHERE balance = 320000 AND is_representative = TRUE
                """, Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM account_consent
                WHERE status = 'active'
                """, Integer.class)).isEqualTo(6);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM "user" u
                JOIN account a ON a.account_id = u.representative_account_id
                """, Integer.class)).isEqualTo(3);
    }

    @Test
    void 거래와_카드와_보험_목데이터는_실행일_기준이다() {
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM "transaction"
                WHERE counterparty_name = '국민연금공단'
                  AND transacted_at::date = CURRENT_DATE - 3
                  AND status = 'completed'
                """, Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM card", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM card_transaction", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM insurance_policy", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT next_payment_date FROM insurance_policy WHERE policy_id = 'ip_demo_a'
                """, LocalDate.class)).isEqualTo(LocalDate.now().plusDays(19));
    }

    @Test
    void 딸_즐겨찾기가_시드된다() {
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM favorite_recipient
                WHERE alias = '딸' AND holder_name = '홍길동'
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void 거래_멱등성키는_중복될_수_없다() {
        jdbc.update("""
                INSERT INTO "transaction"
                    (transaction_id, account_id, idempotency_key, status,
                     transaction_type, amount, transacted_at)
                VALUES ('tx_idempotency_1', 'ac_demo_a', 'progress_same',
                        'pending', '이체', 1000, CURRENT_TIMESTAMP)
                """);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO "transaction"
                    (transaction_id, account_id, idempotency_key, status,
                     transaction_type, amount, transacted_at)
                VALUES ('tx_idempotency_2', 'ac_demo_a', 'progress_same',
                        'pending', '이체', 1000, CURRENT_TIMESTAMP)
                """))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
