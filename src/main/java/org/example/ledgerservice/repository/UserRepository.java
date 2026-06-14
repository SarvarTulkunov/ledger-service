package org.example.ledgerservice.repository;

import java.util.UUID;
import org.example.ledgerservice.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {
}
