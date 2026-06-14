package org.example.ledgerservice.mapper;

import org.example.ledgerservice.dto.TransactionResponse;
import org.example.ledgerservice.model.Transaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TransactionMapper {

    @Mapping(source = "fromAccount.id", target = "fromAccountId")
    @Mapping(source = "toAccount.id", target = "toAccountId")
    TransactionResponse toResponse(Transaction transaction);
}
