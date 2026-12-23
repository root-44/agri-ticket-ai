package com.agri.ticket.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TicketStatusRequest(
        @NotNull @Min(0) @Max(4) Integer toStatus,
        Long assigneeId,
        @Size(max = 255) String remark) {
}
