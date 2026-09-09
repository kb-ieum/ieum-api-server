package com.kbieum.backend.finance.inquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.Card;
import com.kbieum.backend.finance.account.InsurancePolicy;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FinanceInquiryActionHandlerTest {
    private static final ProgressId PROGRESS_ID = new ProgressId("tp_1");
    private final FinanceInquiryService service = mock(FinanceInquiryService.class);
    private final TaskProgressPort progress = mock(TaskProgressPort.class);

    @Test
    void 계좌조회는_대표계좌_결과를_스키마에_맞춰_반환하고_단계를_완료한다() {
        Account account = new Account("ac_1", "us_1", "co_1", "국민은행", "1234-**-****56",
                "입출금", new BigDecimal("320000"), true, Instant.EPOCH, Instant.EPOCH);
        when(service.findAccountsForConversation("us_1", "dev_1"))
                .thenReturn(new FinanceInquiryService.AccountInquiryResult(List.of(account), true));
        when(service.findTransactionsForConversation("us_1", "ac_1")).thenReturn(List.of());

        ActionOutcome outcome = new Fin01AccountInquiryActionHandler(service, progress).complete(request());

        assertThat(outcome.next().id()).isEqualTo(StateId.INQUIRY_COMPLETED.name());
        assertThat(outcome.next().data()).containsEntry("inquiry_type", "account");
        assertThat((List<?>) outcome.next().data().get("items")).hasSize(1);
        verify(progress).completeStep(PROGRESS_ID);
    }

    @Test
    void 카드조회는_카드와_이번달_사용액을_반환한다() {
        Card card = mock(Card.class);
        when(card.getCardId()).thenReturn("cd_1");
        when(card.getUserId()).thenReturn("us_1");
        when(card.getCardName()).thenReturn("국민카드");
        when(card.getCardNumberMasked()).thenReturn("1234-****-****-5678");
        when(card.getPaymentDueDay()).thenReturn(15);
        when(service.findCardsForConversation("us_1", "dev_1")).thenReturn(List.of(
                new FinanceInquiryService.CardInquiryResult(card, new BigDecimal("284300"))));
        when(service.findCardTransactionsForConversation("us_1", "cd_1")).thenReturn(List.of());

        ActionOutcome outcome = new Fin02CardInquiryActionHandler(service, progress).complete(request());

        assertThat(outcome.next().data()).containsEntry("inquiry_type", "card");
        assertThat((List<?>) outcome.next().data().get("items")).hasSize(1);
        verify(progress).completeStep(PROGRESS_ID);
    }

    @Test
    void 보험조회는_가입현황을_반환한다() {
        InsurancePolicy policy = mock(InsurancePolicy.class);
        when(policy.getProductName()).thenReturn("든든암보험");
        when(policy.getInsurerName()).thenReturn("KB손해보험");
        when(policy.getPremiumAmount()).thenReturn(new BigDecimal("45000"));
        when(policy.getPaymentStatus()).thenReturn("정상");
        when(policy.getNextPaymentDate()).thenReturn(LocalDate.of(2026, 9, 25));
        when(service.findInsurancesForConversation("us_1", "dev_1")).thenReturn(List.of(policy));

        ActionOutcome outcome = new Fin03InsuranceInquiryActionHandler(service, progress).complete(request());

        assertThat(outcome.next().data()).containsEntry("inquiry_type", "insurance");
        assertThat((List<?>) outcome.next().data().get("items")).hasSize(1);
        verify(progress).completeStep(PROGRESS_ID);
    }

    @Test
    void 게이트가_만료되면_조회결과대신_REAUTH_REQUIRED를_반환하고_완료하지_않는다() {
        when(service.findAccountsForConversation("us_1", "dev_1"))
                .thenThrow(new ApiException(ErrorCode.REAUTH_REQUIRED, "최근 본인인증이 필요합니다"));

        ActionOutcome outcome = new Fin01AccountInquiryActionHandler(service, progress).complete(request());

        assertThat(outcome.next().id()).isEqualTo(StateId.REAUTH_REQUIRED.name());
        assertThat(outcome.next().data()).containsEntry("resume_hint", "잔액 확인");
        verify(progress, never()).completeStep(PROGRESS_ID);
    }

    @Test
    void 빈_계좌조회에는_다음_행동을_포함한다() {
        when(service.findAccountsForConversation("us_1", "dev_1"))
                .thenReturn(new FinanceInquiryService.AccountInquiryResult(List.of(), false));

        ActionOutcome outcome = new Fin01AccountInquiryActionHandler(service, progress).complete(request());

        assertThat((List<?>) outcome.next().data().get("items")).isEmpty();
        Map<?, ?> emptyAction = (Map<?, ?>) outcome.next().data().get("empty_action");
        assertThat(emptyAction.get("action")).isEqualTo("LINK_ACCOUNT");
    }

    private static ActionRequest request() {
        return new ActionRequest("us_1", "dev_1", "cs_1", null, "ti_1", PROGRESS_ID,
                Map.of(), Map.of());
    }
}
