package com.agri.ticket.dto;

import jakarta.validation.constraints.NotNull;

public record TicketConfirmRequest(@NotNull Long assigneeId) {
}
