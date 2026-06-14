package org.example.ledgerservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TransferRequest {

    private static final String UUID_REGEXP =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    @NotBlank
    @Pattern(regexp = UUID_REGEXP, message = "must be a valid UUID")
    private String fromAccountId;

    @NotBlank
    @Pattern(regexp = UUID_REGEXP, message = "must be a valid UUID")
    private String toAccountId;

    @Positive
    private long amount;

    @NotBlank
    @Pattern(regexp = "USD|EUR|GBP|JPY|KRW|BHD|KWD|UZS", message = "unsupported currency")
    private String currency;

    @NotBlank
    private String idempotencyKey;
}
