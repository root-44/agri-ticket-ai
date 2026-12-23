package com.agri.ticket.service;

public enum TicketStatus {
    DRAFT(0), ASSIGNED(1), PROCESSING(2), COMPLETED(3), CANCELLED(4);

    private final int code;

    TicketStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static boolean canTransition(int from, int to) {
        return switch (from) {
            case 0 -> to == 1 || to == 4;
            case 1 -> to == 2 || to == 4;
            case 2 -> to == 3 || to == 4;
            default -> false;
        };
    }
}
