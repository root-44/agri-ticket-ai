package com.agri.ticket.dto;

import com.agri.ticket.entity.Ticket;
import com.agri.ticket.entity.TicketEvent;

import java.util.List;

public record TicketDetailResponse(Ticket ticket, List<TicketEvent> events) {
}
