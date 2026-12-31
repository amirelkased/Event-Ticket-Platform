package org.elkased.eventticketplatform;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.persistence.EntityManager;
import org.elkased.eventticketplatform.domain.entities.Event;
import org.elkased.eventticketplatform.domain.entities.EventStatusEnum;
import org.elkased.eventticketplatform.domain.entities.QrCode;
import org.elkased.eventticketplatform.domain.entities.QrCodeStatusEnum;
import org.elkased.eventticketplatform.domain.entities.Ticket;
import org.elkased.eventticketplatform.domain.entities.TicketStatusEnum;
import org.elkased.eventticketplatform.domain.entities.TicketType;
import org.elkased.eventticketplatform.domain.entities.User;
import org.elkased.eventticketplatform.repositories.EventRepository;
import org.elkased.eventticketplatform.repositories.QrCodeRepository;
import org.elkased.eventticketplatform.repositories.TicketRepository;
import org.elkased.eventticketplatform.repositories.TicketTypeRepository;
import org.elkased.eventticketplatform.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(LoginAndRolesSecurityTest.TestJwtConfig.class)
@Transactional
class LoginAndRolesSecurityTest {

    private static final String ISSUER = "http://localhost:9090/realms/event-ticket-platform";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TicketTypeRepository ticketTypeRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private QrCodeRepository qrCodeRepository;

    @Autowired
    private EntityManager entityManager;

    private User organizerA;
    private User organizerB;
    private User staffUser;
    private User attendeeA;
    private User attendeeB;
    private Event publishedEventA;
    private TicketType ticketTypeA;
    private Ticket ticketA;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();

        organizerA = saveUser(UUID.randomUUID(), "orgA", "orga@test.com", now);
        organizerB = saveUser(UUID.randomUUID(), "orgB", "orgb@test.com", now);
        staffUser = saveUser(UUID.randomUUID(), "staff1", "staff1@test.com", now);
        attendeeA = saveUser(UUID.randomUUID(), "attA", "atta@test.com", now);
        attendeeB = saveUser(UUID.randomUUID(), "attB", "attb@test.com", now);

        publishedEventA = Event.builder()
                .name("Sample Tech Summit")
                .venue("Main Hall")
                .start(now.plusDays(10))
                .end(now.plusDays(11))
                .salesStart(now.minusDays(5))
                .salesEnd(now.plusDays(9))
                .status(EventStatusEnum.PUBLISHED)
                .organizer(organizerA)
                .createdAt(now)
                .updated(now)
                .build();
        publishedEventA = eventRepository.save(publishedEventA);

        ticketTypeA = TicketType.builder()
                .name("General")
                .price(50.0)
                .description("General Admission")
                .totalAvailable(10)
                .event(publishedEventA)
                .createdAt(now)
                .updated(now)
                .build();
        ticketTypeA = ticketTypeRepository.save(ticketTypeA);

        ticketA = Ticket.builder()
                .status(TicketStatusEnum.PURCHASED)
                .ticketType(ticketTypeA)
                .purchaser(attendeeA)
                .ticketValidations(new ArrayList<>())
                .qrCodes(new ArrayList<>())
                .createdAt(now)
                .updated(now)
                .build();
        ticketA = ticketRepository.save(ticketA);

        QrCode qrCode = QrCode.builder()
                .id(UUID.randomUUID())
                .status(QrCodeStatusEnum.ACTIVE)
                .value(Base64.getEncoder().encodeToString("test-qr".getBytes()))
                .ticket(ticketA)
                .createdAt(now)
                .updated(now)
                .build();
        qrCodeRepository.save(qrCode);

        // Flush and clear so MockMvc requests load fresh entities from H2 just like real HTTP requests
        entityManager.flush();
        entityManager.clear();
    }

    private User saveUser(UUID id, String name, String email, LocalDateTime now) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setCreatedAt(now);
        u.setUpdated(now);
        return userRepository.save(u);
    }

    private String createToken(UUID sub, String username, String email, List<String> roles, Instant exp) throws JOSEException {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(sub.toString())
                .issueTime(Date.from(exp.minusSeconds(300)))
                .expirationTime(Date.from(exp))
                .claim("preferred_username", username)
                .claim("realm_access", Map.of("roles", roles));
        if (email != null) {
            claims.claim("email", email);
        }
        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader(JWSAlgorithm.RS256),
                claims.build()
        );
        signedJWT.sign(new RSASSASigner(TestJwtConfig.PRIVATE_KEY));
        return signedJWT.serialize();
    }

    private String validToken(User user, List<String> roles) throws JOSEException {
        return createToken(user.getId(), user.getName(), user.getEmail(), roles, Instant.now().plusSeconds(600));
    }

    private String validEventJson() {
        return """
                {
                  "name": "New Test Event",
                  "venue": "Test Venue",
                  "status": "PUBLISHED",
                  "ticketTypes": [
                    {
                      "name": "Standard",
                      "price": 25.0,
                      "description": "Standard seat",
                      "totalAvailable": 100
                    }
                  ]
                }
                """;
    }

    private String updateEventJson(UUID eventId) {
        return """
                {
                  "id": "%s",
                  "name": "Updated Event",
                  "venue": "Updated Venue",
                  "status": "PUBLISHED",
                  "ticketTypes": [
                    {
                      "id": "%s",
                      "name": "General",
                      "price": 60.0,
                      "description": "Updated",
                      "totalAvailable": 10
                    }
                  ]
                }
                """.formatted(eventId, ticketTypeA.getId());
    }

    // -------------------------------------------------------------------------
    // User provisioning (TC-LOGIN-10, TC-LOGIN-11)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TC-LOGIN-10: UserProvisioningFilter creates user on first API call")
    void tcLogin10_userProvisioningOnFirstCall() throws Exception {
        UUID newUserId = UUID.randomUUID();
        String token = createToken(newUserId, "new_umama", "new.umama@test.com",
                List.of("ROLE_ATTENDEE"), Instant.now().plusSeconds(600));

        assertThat(userRepository.existsById(newUserId)).isFalse();

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(userRepository.existsById(newUserId)).isTrue();
    }

    @Test
    @DisplayName("TC-LOGIN-11: Missing email claim should not throw 500")
    void tcLogin11_missingEmailClaimShouldNotThrow500() throws Exception {
        UUID newUserId = UUID.randomUUID();
        String token = createToken(newUserId, "no_email_user", null,
                List.of("ROLE_ATTENDEE"), Instant.now().plusSeconds(600));

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError());
    }

    // -------------------------------------------------------------------------
    // Role prefix enforcement & dual role (TC-ROLE-04, TC-ROLE-05, TC-ROLE-11)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TC-ROLE-04: ORGANIZER without ROLE_ prefix is forbidden on GET /api/v1/events")
    void tcRole04_organizerWithoutRolePrefixForbidden() throws Exception {
        String token = validToken(organizerA, List.of("ORGANIZER"));

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-ROLE-05: STAFF without ROLE_ prefix is forbidden on POST /api/v1/ticket-validations")
    void tcRole05_staffWithoutRolePrefixForbidden() throws Exception {
        String token = validToken(staffUser, List.of("STAFF"));

        mockMvc.perform(post("/api/v1/ticket-validations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-ROLE-11: User with ROLE_ORGANIZER and ROLE_STAFF can access both endpoints")
    void tcRole11_dualRoleOrganizerAndStaff() throws Exception {
        String token = validToken(organizerA, List.of("ROLE_ORGANIZER", "ROLE_STAFF"));

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/ticket-validations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"));
    }

    // -------------------------------------------------------------------------
    // Public endpoints & auth errors (TC-API-01 .. TC-API-05)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TC-API-01: GET /api/v1/published-events is public (200 OK)")
    void tcApi01_listPublishedEventsPublic() throws Exception {
        mockMvc.perform(get("/api/v1/published-events").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Sample Tech Summit"));
    }

    @Test
    @DisplayName("TC-API-02: GET /api/v1/published-events/{id} is public (200 OK)")
    void tcApi02_getPublishedEventPublic() throws Exception {
        mockMvc.perform(get("/api/v1/published-events/{id}", publishedEventA.getId()).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sample Tech Summit"));
    }

    @Test
    @DisplayName("TC-API-03: Protected endpoints reject missing token with 401")
    void tcApi03_protectedEndpointsRequireToken() throws Exception {
        mockMvc.perform(get("/api/v1/events").with(anonymous()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/events/create").with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEventJson()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tickets").with(anonymous()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/ticket-validations").with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/events/{e}/ticket-types/{t}/tickets",
                        publishedEventA.getId(), ticketTypeA.getId()).with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("TC-API-04: Protected endpoints reject malformed JWT with 401")
    void tcApi04_malformedJwtRejected() throws Exception {
        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("TC-API-05: Protected endpoints reject JWT expired more than 1 minute ago with 401")
    void tcApi05_expiredJwtRejected() throws Exception {
        // Expired 90 seconds ago (more than 1 minute past exp / default clock skew)
        String expiredToken = createToken(attendeeA.getId(), attendeeA.getName(), attendeeA.getEmail(),
                List.of("ROLE_ATTENDEE"), Instant.now().minusSeconds(90));

        mockMvc.perform(get("/api/v1/tickets")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // Role-based access control (TC-API-06 .. TC-API-11)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TC-API-06: ROLE_ORGANIZER can access GET /api/v1/events (200 OK)")
    void tcApi06_organizerCanListEvents() throws Exception {
        String token = validToken(organizerA, List.of("ROLE_ORGANIZER"));

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Sample Tech Summit"));
    }

    @Test
    @DisplayName("TC-API-07: ROLE_STAFF and ROLE_ATTENDEE get 403 on GET /api/v1/events")
    void tcApi07_nonOrganizerForbiddenOnListEvents() throws Exception {
        String staffToken = validToken(staffUser, List.of("ROLE_STAFF"));
        String attendeeToken = validToken(attendeeA, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + attendeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-08 (ATTENDEE): ROLE_ATTENDEE should get 403 on POST /api/v1/events/create")
    void tcApi08_attendeeForbiddenOnCreateEvent() throws Exception {
        String attendeeToken = validToken(attendeeA, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(post("/api/v1/events/create")
                        .header("Authorization", "Bearer " + attendeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEventJson()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-08 (STAFF): ROLE_STAFF should get 403 on POST /api/v1/events/create")
    void tcApi08_staffForbiddenOnCreateEvent() throws Exception {
        String staffToken = validToken(staffUser, List.of("ROLE_STAFF"));

        mockMvc.perform(post("/api/v1/events/create")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEventJson()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-09 (GET): ROLE_ATTENDEE should get 403 on GET /api/v1/events/{eventId}")
    void tcApi09_attendeeForbiddenOnGetEvent() throws Exception {
        String attendeeToken = validToken(attendeeA, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(get("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + attendeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-09 (PUT): ROLE_STAFF should get 403 on PUT /api/v1/events/{eventId}")
    void tcApi09_staffForbiddenOnUpdateEvent() throws Exception {
        String staffToken = validToken(staffUser, List.of("ROLE_STAFF"));

        mockMvc.perform(put("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateEventJson(publishedEventA.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-09 (DELETE): ROLE_ATTENDEE should get 403 on DELETE /api/v1/events/{eventId}")
    void tcApi09_attendeeForbiddenOnDeleteEvent() throws Exception {
        String attendeeToken = validToken(attendeeA, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(delete("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + attendeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-10: ROLE_STAFF can call POST /api/v1/ticket-validations with ticket ID (MANUAL)")
    void tcApi10_staffCanValidateTicketManually() throws Exception {
        String staffToken = validToken(staffUser, List.of("ROLE_STAFF"));

        mockMvc.perform(post("/api/v1/ticket-validations")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"));
    }

    @Test
    @DisplayName("TC-API-11 (ATTENDEE): ROLE_ATTENDEE should get 403 on POST /api/v1/ticket-validations")
    void tcApi11_attendeeForbiddenOnTicketValidation() throws Exception {
        String attendeeToken = validToken(attendeeA, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(post("/api/v1/ticket-validations")
                        .header("Authorization", "Bearer " + attendeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-API-11 (ORGANIZER): ROLE_ORGANIZER should get 403 on POST /api/v1/ticket-validations")
    void tcApi11_organizerForbiddenOnTicketValidation() throws Exception {
        String organizerToken = validToken(organizerA, List.of("ROLE_ORGANIZER"));

        mockMvc.perform(post("/api/v1/ticket-validations")
                        .header("Authorization", "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id": "%s", "method": "MANUAL"}
                                """.formatted(ticketA.getId())))
                .andExpect(status().isForbidden());
    }

    // -------------------------------------------------------------------------
    // Ownership checks (TC-API-12, TC-API-13)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TC-API-12: Organizer B gets 404 on GET, 400 on PUT, 204 on DELETE but Event A still exists")
    void tcApi12_organizerBCannotAccessOrganizerAEvent() throws Exception {
        String orgBToken = validToken(organizerB, List.of("ROLE_ORGANIZER"));
        String orgAToken = validToken(organizerA, List.of("ROLE_ORGANIZER"));

        mockMvc.perform(get("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + orgBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + orgBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateEventJson(publishedEventA.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + orgBToken))
                .andExpect(status().isNoContent());

        // Event A must still exist for Organizer A
        mockMvc.perform(get("/api/v1/events/{eventId}", publishedEventA.getId())
                        .header("Authorization", "Bearer " + orgAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sample Tech Summit"));
    }

    @Test
    @DisplayName("TC-API-13 (Ticket): User B gets 404 on User A's ticket details")
    void tcApi13_userBCannotViewUserATicket() throws Exception {
        String userBToken = validToken(attendeeB, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(get("/api/v1/tickets/{ticketId}", ticketA.getId())
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("TC-API-13 (QR Code): User B should get 404 on User A's ticket QR code")
    void tcApi13_userBCannotViewUserATicketQrCode() throws Exception {
        String userBToken = validToken(attendeeB, List.of("ROLE_ATTENDEE"));

        mockMvc.perform(get("/api/v1/tickets/{ticketId}/qr-codes", ticketA.getId())
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());
    }

    @TestConfiguration
    static class TestJwtConfig {
        static final RSAPublicKey PUBLIC_KEY;
        static final RSAPrivateKey PRIVATE_KEY;

        static {
            try {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                KeyPair pair = gen.generateKeyPair();
                PUBLIC_KEY = (RSAPublicKey) pair.getPublic();
                PRIVATE_KEY = (RSAPrivateKey) pair.getPrivate();
            } catch (Exception e) {
                throw new IllegalStateException("Failed to generate RSA test keypair", e);
            }
        }

        @Bean
        @Primary
        JwtDecoder jwtDecoder() {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(PUBLIC_KEY).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
