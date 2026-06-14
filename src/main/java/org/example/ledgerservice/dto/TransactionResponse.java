package org.example.ledgerservice.dto;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.example.ledgerservice.model.Currency;
import org.example.ledgerservice.model.TransactionStatus;
import org.example.ledgerservice.model.TransactionType;

public record TransactionResponse(
        UUID id,
        String idempotencyKey,
        UUID fromAccountId,
        UUID toAccountId,
        long amount,
        Currency currency,
        long toAmount,
        Currency toCurrency,
        TransactionType type,
        TransactionStatus status,
        OffsetDateTime createdAt
) {}
