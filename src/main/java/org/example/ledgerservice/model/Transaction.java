package org.example.ledgerservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.example.ledgerservice.dto.TransferRequest;

@Getter
@Setter
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_account_id")
    private Account fromAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_account_id")
    private Account toAccount;

    @Column(nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, columnDefinition = "VARCHAR(3)")
    private Currency currency;

    @Column(name = "to_amount", nullable = false)
    private long toAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_currency", nullable = false, length = 3, columnDefinition = "VARCHAR(3)")
    private Currency toCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status = TransactionStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    public static Transaction completed(TransferRequest req, Account from, Account to,
                                        long debitAmount, long creditAmount) {
        Transaction tx = new Transaction();
        tx.setIdempotencyKey(req.getIdempotencyKey());
        tx.setFromAccount(from);
        tx.setToAccount(to);
        tx.setAmount(debitAmount);
        tx.setCurrency(from.getCurrency());
        tx.setToAmount(creditAmount);
        tx.setToCurrency(to.getCurrency());
        tx.setType(TransactionType.TRANSFER);
        tx.setStatus(TransactionStatus.COMPLETED);
        return tx;
    }
}
