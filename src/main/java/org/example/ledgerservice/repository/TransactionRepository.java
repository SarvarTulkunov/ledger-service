package org.example.ledgerservice.repository;

import java.util.UUID;
import org.example.ledgerservice.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {
}
