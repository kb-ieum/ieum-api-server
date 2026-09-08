package com.kbieum.backend.finance.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class AccountLinkedAdapterTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountLinkedAdapter adapter = new AccountLinkedAdapter(accounts);

    @Test
    void 요청한_사용자의_계좌가_있을_때만_연동상태다() {
        when(accounts.existsByUserId("us_linked")).thenReturn(true);
        when(accounts.existsByUserId("us_unlinked")).thenReturn(false);

        assertThat(adapter.isLinked("us_linked")).isTrue();
        assertThat(adapter.isLinked("us_unlinked")).isFalse();
        verify(accounts).existsByUserId("us_linked");
        verify(accounts).existsByUserId("us_unlinked");
    }
}
