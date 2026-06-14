package org.example.ledgerservice.service;

import lombok.RequiredArgsConstructor;
import org.example.ledgerservice.dto.TransactionResponse;
import org.example.ledgerservice.dto.TransferRequest;
import org.example.ledgerservice.mapper.TransactionMapper;
import org.example.ledgerservice.model.Account;
import org.example.ledgerservice.model.Currency;
import org.example.ledgerservice.model.Transaction;
import org.example.ledgerservice.repository.AccountRepository;
import org.example.ledgerservice.repository.TransactionRepository;
import org.example.ledgerservice.utils.CurrencyUtils;
import org.example.ledgerservice.exception.AccountNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.example.ledgerservice.utils.CurrencyUtils.convert;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse transfer(TransferRequest req) {

        UUID fromId = UUID.fromString(req.getFromAccountId());
        UUID toId = UUID.fromString(req.getToAccountId());

        // Always lock accounts in consistent ID order to avoid deadlock
        UUID minId = fromId.compareTo(toId) <= 0 ? fromId : toId;
        UUID maxId = fromId.compareTo(toId) <= 0 ? toId : fromId;

        Account first = accountRepository.findByIdWithLock(minId)
                .orElseThrow(() -> new AccountNotFoundException(minId));
        Account second = accountRepository.findByIdWithLock(maxId)
                .orElseThrow(() -> new AccountNotFoundException(maxId));

        Account from = first.getId().equals(fromId) ? first : second;
        Account to = first.getId().equals(toId) ? first : second;

        Currency reqCurrency = Currency.valueOf(req.getCurrency());

        // Both sides are converted independently from the request currency to avoid double-rounding
        long debitAmount  = convert(req.getAmount(), reqCurrency, from.getCurrency());
        long creditAmount = convert(req.getAmount(), reqCurrency, to.getCurrency());

        from.debit(debitAmount);
        to.credit(creditAmount);

        Transaction saved = transactionRepository.save(Transaction.completed(req, from, to, debitAmount, creditAmount));
        return transactionMapper.toResponse(saved);
    }
}
