package com.entrepreneurtn.finance;

import com.entrepreneurtn.finance.messaging.DomainEvent;
import com.entrepreneurtn.finance.messaging.EventPublisher;
import com.entrepreneurtn.finance.service.FinanceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FinanceApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired FinanceService service;
    @MockitoBean EventPublisher publisher;

    static RequestPostProcessor user(String sub) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub))
                .authorities(new SimpleGrantedAuthority("ROLE_ENTREPRENEUR"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @BeforeEach
    void resetMock() {
        Mockito.reset(publisher);
    }

    // ------------------------------------------------------------ helpers

    private static final String INVOICE = """
            {"projectId":%d,"clientName":"Client SARL","issueDate":"2026-12-01","dueDate":"2026-12-31",
             "lines":[{"description":"Conception site","quantity":2,"unitPrice":100.000,"vatRate":19},
                      {"description":"Hébergement","quantity":1,"unitPrice":50.000,"vatRate":0}]}
            """;

    private long createInvoice(String owner, long projectId) throws Exception {
        String body = mvc.perform(post("/api/invoices").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(INVOICE.formatted(projectId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private void setStatus(String owner, long invoiceId, String newStatus, int expected) throws Exception {
        mvc.perform(patch("/api/invoices/" + invoiceId + "/status").with(user(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + newStatus + "\"}"))
                .andExpect(status().is(expected));
    }

    private void transaction(String owner, long projectId, String type, String amount, String date) throws Exception {
        mvc.perform(post("/api/transactions").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":%d,\"type\":\"%s\",\"category\":\"VENTES\",\"amount\":%s,\"date\":\"%s\"}"
                                .formatted(projectId, type, amount, date)))
                .andExpect(status().isCreated());
    }

    private static DomainEvent event(String id, String type, Map<String, Object> data) {
        return new DomainEvent(id, type, "test", Instant.now(), data);
    }

    // ------------------------------------------------------------ factures

    @Test
    void createInvoiceComputesTotalAndNumberAndStartsAsDraft() throws Exception {
        long id = createInvoice("owner-a", 1);
        // 2 x 100 + 19 % = 238.000 ; 1 x 50 + 0 % = 50.000 ; total 288.000
        mvc.perform(get("/api/invoices/" + id).with(user("owner-a")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalAmount").value(288.0))
                .andExpect(jsonPath("$.number").value("INV-2026-%05d".formatted(id)))
                .andExpect(jsonPath("$.lines.length()").value(2));
    }

    @Test
    void invalidInvoicesAre400ProblemJson() throws Exception {
        String noLines = "{\"projectId\":1,\"clientName\":\"X\",\"issueDate\":\"2026-12-01\",\"lines\":[]}";
        mvc.perform(post("/api/invoices").with(user("owner-a")).contentType(MediaType.APPLICATION_JSON).content(noLines))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("problem+json")));

        String badQuantity = "{\"projectId\":1,\"clientName\":\"X\",\"issueDate\":\"2026-12-01\",\"lines\":"
                + "[{\"description\":\"a\",\"quantity\":0,\"unitPrice\":10}]}";
        mvc.perform(post("/api/invoices").with(user("owner-a")).contentType(MediaType.APPLICATION_JSON).content(badQuantity))
                .andExpect(status().isBadRequest());

        String dueBeforeIssue = "{\"projectId\":1,\"clientName\":\"X\",\"issueDate\":\"2026-12-10\",\"dueDate\":\"2026-12-01\","
                + "\"lines\":[{\"description\":\"a\",\"quantity\":1,\"unitPrice\":10}]}";
        mvc.perform(post("/api/invoices").with(user("owner-a")).contentType(MediaType.APPLICATION_JSON).content(dueBeforeIssue))
                .andExpect(status().isBadRequest());
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/projects/1/summary")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/invoices").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownInvoiceIs404AndSomeoneElsesIs403ButAdminCanRead() throws Exception {
        mvc.perform(get("/api/invoices/999999").with(user("owner-a"))).andExpect(status().isNotFound());
        long id = createInvoice("owner-b", 2);
        mvc.perform(get("/api/invoices/" + id).with(user("intrus"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/invoices/" + id).with(admin())).andExpect(status().isOk());
        setStatus("intrus", id, "SENT", 403);
    }

    @Test
    void sendingAnInvoicePublishesInvoiceIssuedOnceAfterCommit() throws Exception {
        long id = createInvoice("owner-c", 3);
        setStatus("owner-c", id, "SENT", 200);

        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(publisher, times(1)).publish(captor.capture());
        DomainEvent e = captor.getValue();
        assertThat(e.type()).isEqualTo("InvoiceIssued");
        assertThat(e.source()).isEqualTo("finance-service");
        assertThat(e.data()).containsEntry("projectId", 3L).containsEntry("invoiceId", id).containsKey("issuedAt");

        setStatus("owner-c", id, "SENT", 409);          // deja SENT : pas de nouvelle publication
        verify(publisher, times(1)).publish(any());
    }

    @Test
    void otherTransitionsDoNotPublishAndForbiddenOnesAre409() throws Exception {
        long id = createInvoice("owner-d", 4);
        setStatus("owner-d", id, "PAID", 409);          // DRAFT -> PAID interdit
        setStatus("owner-d", id, "DRAFT", 409);
        setStatus("owner-d", id, "CANCELLED", 200);     // DRAFT -> CANCELLED autorise
        setStatus("owner-d", id, "SENT", 409);          // CANCELLED est terminal
        verify(publisher, never()).publish(any());

        long id2 = createInvoice("owner-d", 4);
        setStatus("owner-d", id2, "SENT", 200);
        setStatus("owner-d", id2, "OVERDUE", 200);
        setStatus("owner-d", id2, "PAID", 200);
        setStatus("owner-d", id2, "CANCELLED", 409);    // PAID est terminal
    }

    @Test
    void invalidStatusValueIs400() throws Exception {
        long id = createInvoice("owner-e", 5);
        setStatus("owner-e", id, "FINI", 400);
    }

    @Test
    void aFailingBrokerDoesNotBreakTheRequest() throws Exception {
        Mockito.doThrow(new RuntimeException("RabbitMQ injoignable")).when(publisher).publish(any());
        long id = createInvoice("owner-f", 6);
        setStatus("owner-f", id, "SENT", 200);          // la facture est bien SENT malgre l'echec de publication
        mvc.perform(get("/api/invoices/" + id).with(user("owner-f"))).andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    void invoicesOfProjectFilterByStatusAndOwner() throws Exception {
        long a = createInvoice("owner-g", 7);
        createInvoice("owner-g", 7);
        createInvoice("autre-g", 7);
        setStatus("owner-g", a, "SENT", 200);
        mvc.perform(get("/api/projects/7/invoices").with(user("owner-g")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/projects/7/invoices?status=SENT").with(user("owner-g")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/projects/7/invoices").with(admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/projects/7/invoices?status=BIDON").with(user("owner-g"))).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ transactions et bilan

    @Test
    void summaryAddsIncomeMinusExpenseForTheCallerOnly() throws Exception {
        transaction("owner-h", 10, "INCOME", "1000.500", "2026-12-01");
        transaction("owner-h", 10, "INCOME", "500", "2026-12-05");
        transaction("owner-h", 10, "EXPENSE", "400.250", "2026-12-06");
        transaction("autre-h", 10, "INCOME", "99999", "2026-12-06");
        mvc.perform(get("/api/projects/10/summary").with(user("owner-h")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(1500.5))
                .andExpect(jsonPath("$.totalExpense").value(400.25))
                .andExpect(jsonPath("$.balance").value(1100.25));
        mvc.perform(get("/api/projects/10/summary").with(user("inconnu")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void transactionsCanBeFilteredByPeriodWithInclusiveBounds() throws Exception {
        transaction("owner-i", 11, "INCOME", "10", "2026-12-01");
        transaction("owner-i", 11, "INCOME", "20", "2026-12-15");
        transaction("owner-i", 11, "EXPENSE", "5", "2026-12-31");
        mvc.perform(get("/api/projects/11/transactions").with(user("owner-i")))
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/projects/11/transactions?from=2026-12-15&to=2026-12-31").with(user("owner-i")))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/projects/11/transactions?from=2026-12-16").with(user("owner-i")))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/projects/11/transactions?from=pas-une-date").with(user("owner-i"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/projects/11/transactions?from=2026-12-20&to=2026-12-01").with(user("owner-i"))).andExpect(status().isBadRequest());
    }

    @Test
    void invalidTransactionsAre400() throws Exception {
        for (String body : new String[]{
                "{\"projectId\":1,\"type\":\"INCOME\",\"amount\":-5,\"date\":\"2026-12-01\"}",
                "{\"projectId\":1,\"type\":\"INCOME\",\"amount\":0,\"date\":\"2026-12-01\"}",
                "{\"projectId\":1,\"type\":\"AUTRE\",\"amount\":5,\"date\":\"2026-12-01\"}",
                "{\"projectId\":1,\"type\":\"INCOME\",\"amount\":5}"}) {
            mvc.perform(post("/api/transactions").with(user("owner-j")).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    // ------------------------------------------------------------ capital

    @Test
    void capitalSumsContributionsOfTheCaller() throws Exception {
        for (String body : new String[]{
                "{\"projectId\":20,\"contributorName\":\"Badis\",\"amount\":5000,\"contributionDate\":\"2026-11-01\",\"kind\":\"CASH\"}",
                "{\"projectId\":20,\"contributorName\":\"Yakine\",\"amount\":1500.5,\"contributionDate\":\"2026-11-02\",\"kind\":\"IN_KIND\"}"}) {
            mvc.perform(post("/api/capital-contributions").with(user("owner-k")).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated());
        }
        mvc.perform(get("/api/projects/20/capital").with(user("owner-k")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(20))
                .andExpect(jsonPath("$.totalCapital").value(6500.5))
                .andExpect(jsonPath("$.contributions.length()").value(2));
        mvc.perform(get("/api/projects/20/capital").with(user("intrus")))
                .andExpect(jsonPath("$.totalCapital").value(0));
        mvc.perform(post("/api/capital-contributions").with(user("owner-k")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":20,\"contributorName\":\"X\",\"amount\":10,\"contributionDate\":\"2026-11-02\",\"kind\":\"BIDON\"}"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ evenements (asynchrone)

    @Test
    void orderConfirmedCreatesAnExpenseForTheKnownOwnerAndIsIdempotent() throws Exception {
        // le proprietaire du projet 30 est connu par un apport au capital
        mvc.perform(post("/api/capital-contributions").with(user("owner-l")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"projectId\":30,\"contributorName\":\"Badis\",\"amount\":1000,\"contributionDate\":\"2026-11-01\",\"kind\":\"CASH\"}"))
                .andExpect(status().isCreated());

        DomainEvent e = event("ord-1", "OrderConfirmed",
                Map.of("projectId", 30, "orderId", 7, "totalAmount", 250.75, "confirmedAt", "2026-12-02T09:30:00Z"));
        service.handleEvent(e);
        service.handleEvent(e); // meme evenement rejoue : sans effet

        mvc.perform(get("/api/projects/30/summary").with(user("owner-l")))
                .andExpect(jsonPath("$.totalExpense").value(250.75))
                .andExpect(jsonPath("$.balance").value(-250.75));
        JsonNode list = json.readTree(mvc.perform(get("/api/projects/30/transactions").with(user("owner-l")))
                .andReturn().getResponse().getContentAsString());
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("type").asText()).isEqualTo("EXPENSE");
        assertThat(list.get(0).get("date").asText()).isEqualTo("2026-12-02");
        assertThat(list.get(0).get("description").asText()).contains("7");
    }

    @Test
    void orderConfirmedWithUnknownOwnerIsOnlyVisibleToAdmin() throws Exception {
        service.handleEvent(event("ord-2", "OrderConfirmed", Map.of("projectId", 31, "orderId", 1, "totalAmount", "80")));
        mvc.perform(get("/api/projects/31/summary").with(user("n-importe-qui"))).andExpect(jsonPath("$.totalExpense").value(0));
        mvc.perform(get("/api/projects/31/summary").with(admin())).andExpect(jsonPath("$.totalExpense").value(80));
    }

    @Test
    void orderConfirmedUsesTheOwnerIdOfTheEventWhenProvided() throws Exception {
        service.handleEvent(event("ord-3", "OrderConfirmed",
                Map.of("projectId", 32, "orderId", 2, "totalAmount", 15, "ownerId", "owner-m")));
        mvc.perform(get("/api/projects/32/summary").with(user("owner-m"))).andExpect(jsonPath("$.totalExpense").value(15));
    }

    @Test
    void malformedOrUnknownEventsAreIgnoredWithoutError() throws Exception {
        service.handleEvent(event("bad-1", "OrderConfirmed", Map.of("orderId", 1)));                               // pas de projectId
        service.handleEvent(event("bad-2", "OrderConfirmed", Map.of("projectId", 40, "totalAmount", "abc")));     // montant illisible
        service.handleEvent(event("bad-3", "OrderConfirmed", Map.of("projectId", 40, "totalAmount", -5)));        // montant negatif
        service.handleEvent(event(null, "OrderConfirmed", Map.of("projectId", 40, "totalAmount", 5)));            // pas d'id
        service.handleEvent(event("bad-4", "TypeInconnu", Map.of("projectId", 40)));
        mvc.perform(get("/api/projects/40/summary").with(admin())).andExpect(jsonPath("$.totalExpense").value(0));
    }
}
