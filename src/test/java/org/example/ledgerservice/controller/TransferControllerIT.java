package org.example.ledgerservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.example.ledgerservice.AbstractIT;
import org.example.ledgerservice.dto.TransactionResponse;
import org.example.ledgerservice.dto.TransferRequest;
import org.example.ledgerservice.model.Account;
import org.example.ledgerservice.model.AccountStatus;
import org.example.ledgerservice.model.Currency;
import org.example.ledgerservice.model.User;
import org.example.ledgerservice.repository.AccountRepository;
import org.example.ledgerservice.repository.TransactionRepository;
import org.example.ledgerservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class TransferControllerIT extends AbstractIT {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;
    @Autowired
    UserRepository userRepository;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    TransactionRepository transactionRepository;

    private Account fromAccount;
    private Account toAccount;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();

        User user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail("test@example.com");
        user.setPassword("hashed");
        userRepository.save(user);

        fromAccount = new Account();
        fromAccount.setUser(user);
        fromAccount.setCurrency(Currency.USD);
        fromAccount.setBalance(1000_00L); // 1000.00 USD
        accountRepository.save(fromAccount);

        toAccount = new Account();
        toAccount.setUser(user);
        toAccount.setCurrency(Currency.USD);
        toAccount.setBalance(500_00L);   //  500.00 USD
        accountRepository.save(toAccount);
    }

    @Test
    void transfer_happyPath_returns201WithTransactionBody() throws Exception {
        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 100_00L, "USD");

        MvcResult result = mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.amount").value(100_00))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.toCurrency").value("USD"))
                .andReturn();

        TransactionResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), TransactionResponse.class);
        assertThat(response.fromAccountId()).isEqualTo(fromAccount.getId());
        assertThat(response.toAccountId()).isEqualTo(toAccount.getId());
        assertThat(response.idempotencyKey()).isEqualTo(req.getIdempotencyKey());
    }

    @Test
    void transfer_crossCurrency_returns201WithConvertedToAmount() throws Exception {
        toAccount.setCurrency(Currency.EUR);
        accountRepository.save(toAccount);

        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 100_00L, "USD");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.toCurrency").value("EUR"))
                .andExpect(jsonPath("$.amount").value(100_00))
                // 100 USD ≈ 92.59 EUR → ~9259 cents
                .andExpect(jsonPath("$.toAmount").value(9259));
    }

    @Test
    void transfer_duplicateIdempotencyKey_returns409() throws Exception {
        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 10_00L, "USD");
        req.setIdempotencyKey("idempotency-key-abc");
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("idempotency key")));
    }

    @Test
    void transfer_insufficientFunds_returns422() throws Exception {
        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 9_999_999_00L, "USD");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("Insufficient funds")));
    }

    @Test
    void transfer_accountNotFound_returns404() throws Exception {
        TransferRequest req = request(UUID.randomUUID(), toAccount.getId(), 1_00L, "USD");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("Account not found")));
    }

    @Test
    void transfer_blockedSourceAccount_returns422() throws Exception {
        fromAccount.setStatus(AccountStatus.BLOCKED);
        accountRepository.save(fromAccount);

        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 1_00L, "USD");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("not active")));
    }

    @Test
    void transfer_invalidRequestBody_returns400WithFieldErrors() throws Exception {
        String invalidJson = """
                {
                  "fromAccountId": "not-a-uuid",
                  "toAccountId": "",
                  "amount": -50,
                  "currency": "XYZ",
                  "idempotencyKey": ""
                }
                """;

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", notNullValue()));
    }

    @Test
    void transfer_zeroAmount_returns400() throws Exception {
        TransferRequest req = request(fromAccount.getId(), toAccount.getId(), 0L, "USD");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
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
}
