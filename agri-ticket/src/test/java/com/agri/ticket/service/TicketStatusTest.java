package com.agri.ticket.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketStatusTest {

    @Test
    void allowsOnlySpecifiedTransitions() {
        assertTrue(TicketStatus.canTransition(0, 1));
        assertTrue(TicketStatus.canTransition(1, 2));
        assertTrue(TicketStatus.canTransition(2, 3));
        assertTrue(TicketStatus.canTransition(0, 4));
        assertTrue(TicketStatus.canTransition(1, 4));
        assertTrue(TicketStatus.canTransition(2, 4));
    }

    @Test
    void rejectsSkippedReverseAndTerminalTransitions() {
        assertFalse(TicketStatus.canTransition(0, 2));
        assertFalse(TicketStatus.canTransition(0, 3));
        assertFalse(TicketStatus.canTransition(2, 1));
        assertFalse(TicketStatus.canTransition(3, 4));
        assertFalse(TicketStatus.canTransition(4, 1));
    }
}
