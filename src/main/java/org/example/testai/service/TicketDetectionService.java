package org.example.testai.service;

import jakarta.servlet.http.HttpSession;
import org.example.testai.dto.TicketContextDTO;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class TicketDetectionService {

    private final TicketContextService ticketContextService;

    public TicketDetectionService(TicketContextService ticketContextService) {
        this.ticketContextService = ticketContextService;
    }

    public Optional<TicketContextDTO> detectAndBindContextSilently(
            HttpSession session,
            String message,
            String requestEmail
    ) {
        if (ticketContextService.hasActiveTicket(session)) {
            return Optional.empty();
        }

        return ticketContextService.resolveFromIdentifiers(session, message, requestEmail);
    }
}
