package com.twiggy.mcp;

import com.twiggy.order.OrderService;
import com.twiggy.order.OrderView;
import com.twiggy.order.Preview;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** Ordering for AI assistants. "Destructive" tells a client to ask its user before the call; the real lock is OrderService. */
@Component
class OrderTools {

    private static final String ORDER_ID = "id from place_order, like ord_7";

    private final ToolRunner tools;
    private final OrderService orders;

    OrderTools(ToolRunner tools, OrderService orders) {
        this.tools = tools;
        this.orders = orders;
    }

    @McpTool(name = "preview_order", generateOutputSchema = true,
            description = "Check the cart and get a confirmation_id for exactly this cart, valid for 5 minutes. This places "
                    + "nothing. Show the user the dishes, total, time, delivery address and warnings, ask for their yes, and "
                    + "wait for it.",
            annotations = @McpTool.McpAnnotations(title = "Preview order", readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    Preview previewOrder(CallToolRequest request) {
        return tools.run(request, orders::preview);
    }

    @McpTool(name = "place_order", generateOutputSchema = true,
            description = "Place the order. Call it only after the user said yes to this exact preview. Above ₹2,000 the first "
                    + "call answers RECONFIRMATION_REQUIRED with a token: ask the user to confirm the total once more, then "
                    + "call again with both ids. A confirmation_id works once.",
            annotations = @McpTool.McpAnnotations(title = "Place order", readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    OrderView placeOrder(CallToolRequest request,
                         @McpToolParam(description = "id from preview_order, like cnf_...") String confirmation_id,
                         @McpToolParam(required = false, description = "only from a RECONFIRMATION_REQUIRED answer, after the "
                                 + "user's second yes") String reconfirmation_token) {
        return tools.run(request, userId -> orders.place(userId, confirmation_id, reconfirmation_token));
    }

    @McpTool(name = "track_order", generateOutputSchema = true,
            description = "Status and minutes left: PLACED, ACCEPTED, PREPARING, OUT_FOR_DELIVERY, DELIVERED or CANCELLED. "
                    + "Without order_id: the latest order.",
            annotations = @McpTool.McpAnnotations(title = "Track order", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    OrderView trackOrder(CallToolRequest request,
                         @McpToolParam(required = false, description = ORDER_ID) String order_id) {
        return tools.run(request, userId -> orders.track(userId, order_id));
    }

    @McpTool(name = "cancel_order", generateOutputSchema = true,
            description = "Cancel an order when the user asks for it. Works only while it is PLACED or ACCEPTED: about the "
                    + "first 90 seconds.",
            annotations = @McpTool.McpAnnotations(title = "Cancel order", readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    OrderView cancelOrder(CallToolRequest request, @McpToolParam(description = ORDER_ID) String order_id) {
        return tools.run(request, userId -> orders.cancel(userId, order_id));
    }
}
