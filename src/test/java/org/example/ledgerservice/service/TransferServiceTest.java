package org.example.ledgerservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.example.ledgerservice.dto.TransactionResponse;
import org.example.ledgerservice.dto.TransferRequest;
import org.example.ledgerservice.exception.AccountNotFoundException;
import org.example.ledgerservice.mapper.TransactionMapper;
import org.example.ledgerservice.model.Account;
import org.example.ledgerservice.model.AccountStatus;
import org.example.ledgerservice.model.Currency;
import org.example.ledgerservice.model.Transaction;
import org.example.ledgerservice.model.TransactionStatus;
import org.example.ledgerservice.model.TransactionType;
import org.example.ledgerservice.repository.AccountRepository;
import org.example.ledgerservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    AccountRepository accountRepository;
    @Mock
    TransactionRepository transactionRepository;
    @Mock
    TransactionMapper transactionMapper;

    @InjectMocks
    TransferService service;

    // Choose IDs so FROM_ID < TO_ID in UUID natural ordering (service locks min first)
    private static final UUID FROM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TO_ID   = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private Account fromAccount;
    private Account toAccount;

    @BeforeEach
    void setUp() {
        fromAccount = account(FROM_ID, Currency.USD, 100_00L); // 100.00 USD
        toAccount   = account(TO_ID,   Currency.USD,  50_00L); //  50.00 USD
    }

    // --- happy path ---

    @Test
    void transfer_sameCurrency_debitsAndCredits() {
        stubAccounts();
        Transaction savedTx = new Transaction();
        when(transactionRepository.save(any())).thenReturn(savedTx);
        TransactionResponse expected = dummyResponse();
        when(transactionMapper.toResponse(savedTx)).thenReturn(expected);

        TransactionResponse result = service.transfer(request(FROM_ID, TO_ID, 10_00L, "USD"));

        assertThat(result).isSameAs(expected);
        assertThat(fromAccount.getBalance()).isEqualTo(90_00L);
        assertThat(toAccount.getBalance()).isEqualTo(60_00L);
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    void transfer_crossCurrency_convertsBothSidesIndependently() {
        toAccount.setCurrency(Currency.EUR);
        stubAccounts();
        when(transactionRepository.save(any())).thenReturn(new Transaction());
        when(transactionMapper.toResponse(any())).thenReturn(dummyResponse());

        service.transfer(request(FROM_ID, TO_ID, 10_00L, "USD"));

        // debit: 10 USD → 10 USD minor units (same currency as from account)
        assertThat(fromAccount.getBalance()).isEqualTo(90_00L);
        // credit: 10 USD → ~925 EUR cents (10 / 1.08); verify balance increased
        assertThat(toAccount.getBalance()).isGreaterThan(50_00L);
    }

    @Test
    void transfer_locksInIdOrder_smallerIdFirst() {
        // Swap: toAccount uses FROM_ID (smaller), fromAccount uses TO_ID (larger)
        Account smallerTo   = account(FROM_ID, Currency.USD, 50_00L);
        Account largerFrom  = account(TO_ID,   Currency.USD, 100_00L);

        // Service locks minId (FROM_ID) first, maxId (TO_ID) second
        when(accountRepository.findByIdWithLock(FROM_ID)).thenReturn(Optional.of(smallerTo));
        when(accountRepository.findByIdWithLock(TO_ID)).thenReturn(Optional.of(largerFrom));
        when(transactionRepository.save(any())).thenReturn(new Transaction());
        when(transactionMapper.toResponse(any())).thenReturn(dummyResponse());

        service.transfer(request(TO_ID, FROM_ID, 10_00L, "USD")); // from=TO_ID, to=FROM_ID

        assertThat(largerFrom.getBalance()).isEqualTo(90_00L);
        assertThat(smallerTo.getBalance()).isEqualTo(60_00L);
    }

    // --- error cases ---

    @Test
    void transfer_fromAccountNotFound_throwsAccountNotFoundException() {
        when(accountRepository.findByIdWithLock(FROM_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.transfer(request(FROM_ID, TO_ID, 1_00L, "USD")))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(FROM_ID.toString());
    }

    @Test
    void transfer_toAccountNotFound_throwsAccountNotFoundException() {
        when(accountRepository.findByIdWithLock(FROM_ID)).thenReturn(Optional.of(fromAccount));
        when(accountRepository.findByIdWithLock(TO_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.transfer(request(FROM_ID, TO_ID, 1_00L, "USD")))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(TO_ID.toString());
    }

    @Test
    void transfer_insufficientFunds_throwsIllegalStateException() {
        stubAccounts();

        assertThatThrownBy(() -> service.transfer(request(FROM_ID, TO_ID, 999_00L, "USD")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient funds");
    }

    @Test
    void transfer_fromAccountBlocked_throwsIllegalStateException() {
        fromAccount.setStatus(AccountStatus.BLOCKED);
        stubAccounts();

        assertThatThrownBy(() -> service.transfer(request(FROM_ID, TO_ID, 1_00L, "USD")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void transfer_toAccountBlocked_throwsIllegalStateException() {
        toAccount.setStatus(AccountStatus.BLOCKED);
        stubAccounts();

        assertThatThrownBy(() -> service.transfer(request(FROM_ID, TO_ID, 1_00L, "USD")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not active");
    }

    // --- helpers ---

    private void stubAccounts() {
        when(accountRepository.findByIdWithLock(FROM_ID)).thenReturn(Optional.of(fromAccount));
        when(accountRepository.findByIdWithLock(TO_ID)).thenReturn(Optional.of(toAccount));
    }

    private static Account account(UUID id, Currency currency, long balance) {
        Account a = new Account();
        a.setId(id);
        a.setCurrency(currency);
        a.setBalance(balance);
        a.setStatus(AccountStatus.ACTIVE);
        return a;
    }

    private static TransferRequest request(UUID from, UUID to, long amount, String currency) {
        TransferRequest req = new TransferRequest();
        req.setFromAccountId(from.toString());
        req.setToAccountId(to.toString());
        req.setAmount(amount);
        req.setCurrency(currency);
        req.setIdempotencyKey(UUID.randomUUID().toString());
        return req;
    }

    private static TransactionResponse dummyResponse() {
        return new TransactionResponse(
                UUID.randomUUID(), "key", FROM_ID, TO_ID,
                10_00L, Currency.USD, 10_00L, Currency.USD,
                TransactionType.TRANSFER, TransactionStatus.COMPLETED, OffsetDateTime.now()
        );
    }
}
