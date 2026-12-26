package tech.arthurhenrique.ledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tech.arthurhenrique.ledger.repository.AccountRepository;
import tech.arthurhenrique.ledger.repository.LedgerEntryRepository;
import tech.arthurhenrique.ledger.repository.TransferRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LedgerApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private LedgerEntryRepository entries;

    @Autowired
    private TransferRepository transfers;

    @BeforeEach
    void cleanDatabase() {
        entries.deleteAll();
        transfers.deleteAll();
        accounts.deleteAll();
    }

    @Test
    void createsAccountWithOpeningBalance() throws Exception {
        String id = createAccount("Arthur", 10_000);

        mvc.perform(get("/api/accounts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerName").value("Arthur"))
                .andExpect(jsonPath("$.currency").value("BRL"))
                .andExpect(jsonPath("$.balanceCents").value(10_000));

        mvc.perform(get("/api/accounts/" + id + "/entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("OPENING"))
                .andExpect(jsonPath("$.content[0].amountCents").value(10_000));
    }

    @Test
    void createsAccountWithZeroBalanceAndNoEntries() throws Exception {
        String id = createAccount("Maria", 0);

        mvc.perform(get("/api/accounts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanceCents").value(0));
        mvc.perform(get("/api/accounts/" + id + "/entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void transfersBetweenAccountsAndDerivesBalancesFromEntries() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 500);

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "transfer-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 2_500)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountCents").value(2_500))
                .andExpect(jsonPath("$.sourceBalanceCents").value(7_500))
                .andExpect(jsonPath("$.destinationBalanceCents").value(3_000))
                .andExpect(jsonPath("$.replayed").value(false));

        mvc.perform(get("/api/accounts/" + source))
                .andExpect(jsonPath("$.balanceCents").value(7_500));
        mvc.perform(get("/api/accounts/" + destination))
                .andExpect(jsonPath("$.balanceCents").value(3_000));

        // Extrato: débito negativo na origem, crédito positivo no destino.
        mvc.perform(get("/api/accounts/" + source + "/entries"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("DEBIT"))
                .andExpect(jsonPath("$.content[0].amountCents").value(-2_500));
        mvc.perform(get("/api/accounts/" + destination + "/entries"))
                .andExpect(jsonPath("$.content[0].type").value("CREDIT"))
                .andExpect(jsonPath("$.content[0].amountCents").value(2_500));
    }

    @Test
    void statementIsPaginated() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 0);
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/transfers")
                            .header("Idempotency-Key", "page-" + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(transferJson(source, destination, 100)))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/api/accounts/" + source + "/entries?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/accounts/" + source + "/entries?page=1&size=2"))
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void rejectsTransferWithInsufficientFunds() throws Exception {
        String source = createAccount("Arthur", 100);
        String destination = createAccount("Maria", 0);

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "too-much")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 101)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Insufficient funds"));

        // Nada foi gravado: saldos intactos.
        mvc.perform(get("/api/accounts/" + source))
                .andExpect(jsonPath("$.balanceCents").value(100));
        mvc.perform(get("/api/accounts/" + destination))
                .andExpect(jsonPath("$.balanceCents").value(0));
        assertThat(transfers.count()).isZero();
    }

    @Test
    void idempotentReplayReturnsOriginalWithoutDuplicatingEntries() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 0);
        String body = transferJson(source, destination, 1_000);

        MvcResult first = mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "same-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String firstId = json.readTree(first.getResponse().getContentAsString())
                .get("id").asText();

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "same-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstId))
                .andExpect(jsonPath("$.replayed").value(true))
                .andExpect(jsonPath("$.sourceBalanceCents").value(9_000));

        // Um único débito: saldo caiu uma vez só.
        mvc.perform(get("/api/accounts/" + source))
                .andExpect(jsonPath("$.balanceCents").value(9_000));
        assertThat(transfers.count()).isEqualTo(1);
        assertThat(entries.count()).isEqualTo(3); // opening + debit + credit
    }

    @Test
    void sameIdempotencyKeyWithDifferentPayloadConflicts() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 0);

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "conflict-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 1_000)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "conflict-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 2_000)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Idempotency conflict"));

        mvc.perform(get("/api/accounts/" + source))
                .andExpect(jsonPath("$.balanceCents").value(9_000));
    }

    @Test
    void unknownAccountReturns404ProblemDetail() throws Exception {
        mvc.perform(get("/api/accounts/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void transferToUnknownAccountReturns404() throws Exception {
        String source = createAccount("Arthur", 10_000);

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "ghost")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, UUID.randomUUID().toString(), 100)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsSameAccountTransferAndNonPositiveAmount() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 0);

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "self")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, source, 100)))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/transfers")
                        .header("Idempotency-Key", "zero")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amountCents").exists());
    }

    @Test
    void requiresIdempotencyKeyHeader() throws Exception {
        String source = createAccount("Arthur", 10_000);
        String destination = createAccount("Maria", 0);

        mvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(source, destination, 100)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Missing required header"));
    }

    @Test
    void validatesAccountCreation() throws Exception {
        mvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerName\":\"\",\"initialBalanceCents\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.ownerName").exists())
                .andExpect(jsonPath("$.errors.initialBalanceCents").exists());
    }

    private String createAccount(String ownerName, long initialBalanceCents) throws Exception {
        MvcResult result = mvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerName\":\"" + ownerName
                                + "\",\"initialBalanceCents\":" + initialBalanceCents + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return body.get("id").asText();
    }

    private String transferJson(String source, String destination, long amountCents) {
        return "{\"sourceAccountId\":\"" + source
                + "\",\"destinationAccountId\":\"" + destination
                + "\",\"amountCents\":" + amountCents
                + ",\"description\":\"test transfer\"}";
    }
}
