package com.agri.ticket.service.ai;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.entity.Order;
import com.agri.ticket.entity.Ticket;
import com.agri.ticket.service.OrderService;
import com.agri.ticket.service.TicketService;
import com.agri.ticket.service.ToolCallLogService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** 每次请求单独实例化，用户和会话标识来自服务端而非模型入参。 */
public class AgriTicketTools {

    private static final Logger log = LoggerFactory.getLogger(AgriTicketTools.class);

    private final OrderService orderService;
    private final TicketService ticketService;
    private final ToolCallLogService logService;
    private final ObjectMapper objectMapper;
    private final Long userId;
    private final Long conversationId;

    public AgriTicketTools(OrderService orderService, TicketService ticketService,
                           ToolCallLogService logService, ObjectMapper objectMapper,
                           Long userId, Long conversationId) {
        this.orderService = orderService;
        this.ticketService = ticketService;
        this.logService = logService;
        this.objectMapper = objectMapper;
        this.userId = userId;
        this.conversationId = conversationId;
    }

    @Tool(description = "按订单号查询当前登录农户名下的农机订单，不可查询其他用户订单")
    public String queryOrder(@ToolParam(description = "农机订单号，例如 AG2024001") String orderNo) {
        Map<String, Object> args = args("orderNo", orderNo);
        return execute("queryOrder", args, () -> {
            Order order = orderService.getOwnedByOrderNo(userId, orderNo);
            Map<String, Object> result = successResult();
            result.put("orderNo", order.getOrderNo());
            result.put("machineModel", order.getMachineModel());
            result.put("machineSn", order.getMachineSn());
            result.put("buyTime", order.getBuyTime());
            result.put("warrantyEnd", order.getWarrantyEnd());
            result.put("orderStatus", order.getStatus());
            return result;
        });
    }

    @Tool(description = "查询当前登录农户某订单的保修截止日期和是否在保")
    public String queryWarranty(@ToolParam(description = "农机订单号") String orderNo) {
        Map<String, Object> args = args("orderNo", orderNo);
        return execute("queryWarranty", args, () -> {
            Order order = orderService.getOwnedByOrderNo(userId, orderNo);
            LocalDate today = LocalDate.now();
            boolean inWarranty = order.getWarrantyEnd() != null && !order.getWarrantyEnd().isBefore(today);
            Map<String, Object> result = successResult();
            result.put("orderNo", order.getOrderNo());
            result.put("warrantyEnd", order.getWarrantyEnd());
            result.put("inWarranty", inWarranty);
            result.put("remainingDays", order.getWarrantyEnd() == null ? null
                    : ChronoUnit.DAYS.between(today, order.getWarrantyEnd()));
            return result;
        });
    }

    @Tool(description = "创建待农户确认的农机维修工单草稿；建单前必须先查询订单和保修，并收集故障描述")
    public String createTicketDraft(
            @ToolParam(description = "已核实属于当前用户的农机订单号") String orderNo,
            @ToolParam(description = "故障现象描述，最多 500 字") String faultDesc,
            @ToolParam(description = "报修地址，最多 200 字", required = false) String address) {
        Map<String, Object> args = args("orderNo", orderNo);
        args.put("faultDesc", faultDesc);
        args.put("address", address);
        return execute("createTicketDraft", args, () -> {
            Order order = orderService.getOwnedByOrderNo(userId, orderNo);
            Ticket ticket = ticketService.createDraft(userId, conversationId, order, faultDesc, address);
            Map<String, Object> result = successResult();
            result.put("ticketId", ticket.getId());
            result.put("ticketNo", ticket.getTicketNo());
            result.put("status", ticket.getStatus());
            result.put("message", "工单草稿已创建，确认分配后才会进入维修流程");
            return result;
        });
    }

    private String execute(String toolName, Map<String, Object> args, Supplier<Map<String, Object>> action) {
        long start = System.nanoTime();
        String requestJson = toJson(args);
        String responseJson = null;
        boolean success = false;
        try {
            responseJson = toJson(action.get());
            success = true;
            return responseJson;
        } catch (BusinessException ex) {
            responseJson = toJson(errorResult(ex.getMessage()));
            return responseJson;
        } catch (Exception ex) {
            log.error("AI 工具 {} 执行失败", toolName, ex);
            responseJson = toJson(errorResult("工具执行失败，请稍后重试"));
            return responseJson;
        } finally {
            long costMs = (System.nanoTime() - start) / 1_000_000L;
            logService.record(conversationId, toolName, requestJson, responseJson, success, costMs);
        }
    }

    private Map<String, Object> successResult() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        return result;
    }

    private Map<String, Object> errorResult(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", false);
        result.put("message", message);
        return result;
    }

    private Map<String, Object> args(String key, Object value) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put(key, value);
        return args;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("工具数据序列化失败", ex);
        }
    }
}
